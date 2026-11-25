package com.vsp.catalog.lookup.application;

import com.vsp.catalog.lookup.adapter.out.persistence.LookupTypeEntity;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupTypeRepository;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupValueEntity;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupValueRepository;
import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.infra.CacheNames;
import com.vsp.catalog.shared.infra.SnapshotCache;
import com.vsp.catalog.shared.spi.ReservedTypes;
import com.vsp.catalog.shared.web.CatalogException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional
public class LookupAdminService {

    private static final int MAX_DEPTH = 10;

    private final LookupTypeRepository types;
    private final LookupValueRepository values;
    private final SnapshotCache cache;
    private final JsonMapper json;

    public LookupAdminService(
            LookupTypeRepository types, LookupValueRepository values, SnapshotCache cache, JsonMapper json) {
        this.types = types;
        this.values = values;
        this.cache = cache;
        this.json = json;
    }

    // ── types ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public LookupTypeEntity getType(long id) {
        return types.findById(id).orElseThrow(() -> CatalogException.notFound("Lookup type", id));
    }

    @Transactional(readOnly = true)
    public LookupTypeEntity getTypeByCode(String code) {
        return types.findByCode(code).orElseThrow(() -> CatalogException.notFound("Lookup type", code));
    }

    @Transactional(readOnly = true)
    public java.util.List<LookupTypeEntity> listTypes() {
        return types.findAllByOrderByCodeAsc();
    }

    public LookupTypeEntity createType(
            String code, String name, String description, boolean system, boolean hierarchical) {
        if (ReservedTypes.ALL.contains(code)) {
            throw new CatalogException(ErrorCode.RESERVED_CODE, code + " is a reserved catalog type");
        }
        if (types.existsByCode(code)) {
            throw CatalogException.duplicate("Lookup type", code);
        }
        LookupTypeEntity saved = types.save(new LookupTypeEntity(code, name, description, system, hierarchical));
        invalidateType(code);
        return saved;
    }

    public LookupTypeEntity updateType(
            long id, long version, String name, String description, boolean system, boolean hierarchical) {
        LookupTypeEntity t = getType(id);
        t.checkVersion(version);
        t.update(name, description, system, hierarchical);
        invalidateType(t.getCode());
        return types.saveAndFlush(t);
    }

    public void deleteType(long id, long version) {
        LookupTypeEntity t = getType(id);
        t.checkVersion(version);
        if (t.isSystem()) {
            throw new CatalogException(
                    ErrorCode.SYSTEM_RECORD, "System lookup type " + t.getCode() + " cannot be deleted");
        }
        if (values.existsByTypeId(id)) {
            throw new CatalogException(ErrorCode.IN_USE, "Delete the values of " + t.getCode() + " first");
        }
        t.markDeleted();
        types.saveAndFlush(t);
        invalidateType(t.getCode());
    }

    // ── values ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Page<LookupValueEntity> searchValues(long typeId, String q, Pageable pageable) {
        getType(typeId);
        return values.search(typeId, q == null ? "" : q.trim().toLowerCase(Locale.ROOT), pageable);
    }

    @Transactional(readOnly = true)
    public LookupValueEntity getValue(long id) {
        return values.findById(id).orElseThrow(() -> CatalogException.notFound("Lookup value", id));
    }

    public LookupValueEntity createValue(long typeId, String code, LookupValueCommand cmd) {
        LookupTypeEntity t = getType(typeId);
        if (values.findByTypeIdAndCode(typeId, code).isPresent()) {
            throw CatalogException.duplicate("Lookup value", t.getCode() + "/" + code);
        }
        LookupValueEntity v = new LookupValueEntity(typeId, code);
        apply(t, v, cmd);
        LookupValueEntity saved = values.save(v);
        cache.invalidate(CacheNames.CATALOG_ITEMS, t.getCode());
        return saved;
    }

    public LookupValueEntity updateValue(long id, long version, LookupValueCommand cmd) {
        LookupValueEntity v = getValue(id);
        v.checkVersion(version);
        LookupTypeEntity t = getType(v.getTypeId());
        apply(t, v, cmd);
        cache.invalidate(CacheNames.CATALOG_ITEMS, t.getCode());
        return values.saveAndFlush(v);
    }

    /** Upsert by (type, code); used by the CSV import. */
    public void upsertValue(LookupTypeEntity t, String code, LookupValueCommand cmd) {
        LookupValueEntity v =
                values.findByTypeIdAndCode(t.getId(), code).orElseGet(() -> new LookupValueEntity(t.getId(), code));
        apply(t, v, cmd);
        values.saveAndFlush(v);
        cache.invalidate(CacheNames.CATALOG_ITEMS, t.getCode());
    }

    public void deleteValue(long id, long version) {
        LookupValueEntity v = getValue(id);
        v.checkVersion(version);
        if (values.existsByParentId(id)) {
            throw new CatalogException(ErrorCode.IN_USE, "Value " + v.getCode() + " still has child values");
        }
        v.markDeleted();
        values.saveAndFlush(v);
        cache.invalidate(CacheNames.CATALOG_ITEMS, getType(v.getTypeId()).getCode());
    }

    private void apply(LookupTypeEntity type, LookupValueEntity v, LookupValueCommand cmd) {
        if (cmd.labelVi() == null || cmd.labelVi().isBlank()) {
            throw CatalogException.field("label_vi", "is required");
        }
        if (cmd.effectiveFrom() != null
                && cmd.effectiveTo() != null
                && cmd.effectiveTo().isBefore(cmd.effectiveFrom())) {
            throw CatalogException.field("effective_to", "must not be before effective_from");
        }
        if (cmd.parentId() != null) {
            if (!type.isHierarchical()) {
                throw CatalogException.field("parent_id", "type " + type.getCode() + " is not hierarchical");
            }
            checkNoCycle(v.getId(), cmd.parentId());
        }
        v.update(
                cmd.labelVi(),
                cmd.labelEn(),
                cmd.description(),
                cmd.parentId(),
                cmd.sortOrder() == null ? 0 : cmd.sortOrder(),
                cmd.active() == null || cmd.active(),
                cmd.effectiveFrom(),
                cmd.effectiveTo(),
                attributesJson(cmd.attributes()));
    }

    private void checkNoCycle(Long selfId, long parentId) {
        Set<Long> visited = new HashSet<>();
        Long current = parentId;
        for (int depth = 0; current != null; depth++) {
            if (current.equals(selfId) || !visited.add(current)) {
                throw CatalogException.field("parent_id", "would create a cycle");
            }
            if (depth >= MAX_DEPTH) {
                throw CatalogException.field("parent_id", "hierarchy deeper than " + MAX_DEPTH + " levels");
            }
            Long id = current;
            current = values.findById(id)
                    .orElseThrow(() -> CatalogException.field("parent_id", "unknown parent " + id))
                    .getParentId();
        }
    }

    private String attributesJson(Map<String, Object> attributes) {
        return attributes == null ? "{}" : json.writeValueAsString(attributes);
    }

    private void invalidateType(String code) {
        cache.invalidate(CacheNames.LOOKUP_TYPES, CacheNames.ALL_KEY);
        cache.invalidate(CacheNames.CATALOG_ITEMS, code);
    }
}
