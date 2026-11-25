package com.vsp.catalog.lookup.application;

import com.vsp.catalog.lookup.adapter.out.persistence.LookupTypeEntity;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupTypeRepository;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupValueEntity;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupValueRepository;
import com.vsp.catalog.shared.infra.CacheNames;
import com.vsp.catalog.shared.infra.SnapshotCache;
import com.vsp.catalog.shared.spi.CatalogItem;
import com.vsp.catalog.shared.spi.CatalogItemSource;
import com.vsp.catalog.shared.spi.CatalogTypeInfo;
import com.vsp.catalog.shared.spi.ReservedTypes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Every lookup_type is a catalog type; parents may belong to another lookup type. */
@Component
class LookupCatalogSource implements CatalogItemSource {

    private static final TypeReference<List<CatalogTypeInfo>> TYPE_LIST = new TypeReference<>() {};
    private static final TypeReference<Map<String, Object>> ATTRS = new TypeReference<>() {};

    private final LookupTypeRepository types;
    private final LookupValueRepository values;
    private final SnapshotCache cache;
    private final JsonMapper json;

    LookupCatalogSource(
            LookupTypeRepository types, LookupValueRepository values, SnapshotCache cache, JsonMapper json) {
        this.types = types;
        this.values = values;
        this.cache = cache;
        this.json = json;
    }

    @Override
    public boolean supports(String type) {
        return !ReservedTypes.ALL.contains(type)
                && types().stream().anyMatch(t -> t.code().equals(type));
    }

    @Override
    public List<CatalogTypeInfo> types() {
        return cache.get(
                CacheNames.LOOKUP_TYPES,
                CacheNames.ALL_KEY,
                TYPE_LIST,
                () -> types.findAllByOrderByCodeAsc().stream()
                        .map(t -> new CatalogTypeInfo(t.getCode(), t.getName(), "LOOKUP", null))
                        .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogItem> load(String type) {
        LookupTypeEntity t = types.findByCode(type).orElseThrow();
        List<LookupValueEntity> rows = values.findByTypeIdOrderBySortOrderAscCodeAsc(t.getId());
        Map<Long, LookupValueEntity> parents = values
                .findByIdIn(rows.stream()
                        .map(LookupValueEntity::getParentId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(LookupValueEntity::getId, Function.identity()));
        Map<Long, String> typeCodes = new HashMap<>();
        typeCodes.put(t.getId(), t.getCode());
        return rows.stream()
                .map(v -> {
                    LookupValueEntity p = v.getParentId() == null ? null : parents.get(v.getParentId());
                    String parentType = p == null
                            ? null
                            : typeCodes.computeIfAbsent(
                                    p.getTypeId(),
                                    id -> types.findById(id)
                                            .map(LookupTypeEntity::getCode)
                                            .orElse(null));
                    return new CatalogItem(
                            v.getCode(),
                            v.getLabelVi(),
                            v.getLabelEn(),
                            parentType,
                            p == null ? null : p.getCode(),
                            v.getSortOrder(),
                            v.isActive(),
                            v.getEffectiveFrom(),
                            v.getEffectiveTo(),
                            json.readValue(v.getAttributes(), ATTRS));
                })
                .toList();
    }
}
