package com.vsp.catalog.lookup.adapter.in.importing;

import com.vsp.catalog.lookup.adapter.out.persistence.LookupTypeEntity;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupTypeRepository;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupValueEntity;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupValueRepository;
import com.vsp.catalog.lookup.application.LookupAdminService;
import com.vsp.catalog.lookup.application.LookupValueCommand;
import com.vsp.catalog.shared.csv.CsvRow;
import com.vsp.catalog.shared.csv.CsvValues;
import com.vsp.catalog.shared.security.CatalogPermissions;
import com.vsp.catalog.shared.spi.ImportHandler;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * CSV: {@code type_code,code,label_vi,label_en,description,parent_type_code,parent_code,sort_order,is_active,
 * effective_from,effective_to,attributes}. Upsert by (type, code). A parent must exist already or appear earlier in
 * the file. {@code attributes} is a JSON object.
 */
@Component
class LookupValueImportHandler implements ImportHandler {

    private static final TypeReference<Map<String, Object>> ATTRS = new TypeReference<>() {};

    private final LookupTypeRepository types;
    private final LookupValueRepository values;
    private final LookupAdminService admin;
    private final JsonMapper json;

    LookupValueImportHandler(
            LookupTypeRepository types, LookupValueRepository values, LookupAdminService admin, JsonMapper json) {
        this.types = types;
        this.values = values;
        this.admin = admin;
        this.json = json;
    }

    @Override
    public String target() {
        return "LOOKUP_VALUE";
    }

    @Override
    public String requiredPermission() {
        return CatalogPermissions.LOOKUP_MANAGE;
    }

    @Override
    public List<String> requiredColumns() {
        return List.of("type_code", "code", "label_vi");
    }

    @Override
    public List<String> columns() {
        return List.of(
                "type_code",
                "code",
                "label_vi",
                "label_en",
                "description",
                "parent_type_code",
                "parent_code",
                "sort_order",
                "is_active",
                "effective_from",
                "effective_to",
                "attributes");
    }

    private record Parsed(
            LookupTypeEntity type, String code, String parentType, String parentCode, LookupValueCommand cmd) {}

    @Override
    public ImportOutcome apply(List<CsvRow> rows) {
        List<RowError> errors = new ArrayList<>();
        Map<String, Optional<LookupTypeEntity>> typeCache = new HashMap<>();
        Set<String> seen = new HashSet<>();
        List<Parsed> parsed = new ArrayList<>();
        for (CsvRow row : rows) {
            CsvValues v = new CsvValues(row, errors);
            String typeCode = v.required("type_code");
            String code = v.required("code");
            String label = v.required("label_vi");
            Optional<LookupTypeEntity> type =
                    typeCode == null ? Optional.empty() : typeCache.computeIfAbsent(typeCode, types::findByCode);
            if (typeCode != null && type.isEmpty()) {
                v.error("type_code", "unknown lookup type " + typeCode);
            }
            if (code != null && !code.matches("^[A-Za-z0-9][A-Za-z0-9_.\\-]{0,99}$")) {
                v.error("code", "invalid code");
            }
            String parentCode = v.optional("parent_code");
            String parentType = v.optional("parent_type_code");
            if (parentCode != null && parentType == null) {
                parentType = typeCode;
            }
            if (parentCode != null && type.isPresent() && !type.get().isHierarchical()) {
                v.error("parent_code", "type " + typeCode + " is not hierarchical");
            }
            if (parentCode != null && parentType != null && !seen.contains(parentType + "|" + parentCode)) {
                Optional<LookupTypeEntity> pt = typeCache.computeIfAbsent(parentType, types::findByCode);
                if (pt.isEmpty()
                        || values.findByTypeIdAndCode(pt.get().getId(), parentCode)
                                .isEmpty()) {
                    v.error("parent_code", "parent " + parentType + "/" + parentCode + " not found (or later in file)");
                }
            }
            if (typeCode != null && code != null && !seen.add(typeCode + "|" + code)) {
                v.error("code", "duplicated in file");
            }
            LocalDate from = v.date("effective_from", false);
            LocalDate to = v.date("effective_to", false);
            if (from != null && to != null && to.isBefore(from)) {
                v.error("effective_to", "must not be before effective_from");
            }
            Map<String, Object> attrs = null;
            String rawAttrs = v.optional("attributes");
            if (rawAttrs != null) {
                try {
                    attrs = json.readValue(rawAttrs, ATTRS);
                } catch (RuntimeException e) {
                    v.error("attributes", "must be a JSON object");
                }
            }
            int sort = v.integer("sort_order", 0);
            boolean active = v.bool("is_active", true);
            if (type.isPresent() && code != null && label != null) {
                parsed.add(new Parsed(
                        type.get(),
                        code,
                        parentType,
                        parentCode,
                        new LookupValueCommand(
                                label,
                                v.optional("label_en"),
                                v.optional("description"),
                                null,
                                sort,
                                active,
                                from,
                                to,
                                attrs)));
            }
        }
        if (!errors.isEmpty()) {
            return ImportOutcome.failed(errors);
        }
        for (Parsed p : parsed) {
            Long parentId = null;
            if (p.parentCode() != null) {
                LookupTypeEntity pt = typeCache
                        .computeIfAbsent(p.parentType(), types::findByCode)
                        .orElseThrow();
                parentId = values.findByTypeIdAndCode(pt.getId(), p.parentCode())
                        .map(LookupValueEntity::getId)
                        .orElseThrow();
            }
            LookupValueCommand c = p.cmd();
            admin.upsertValue(
                    p.type(),
                    p.code(),
                    new LookupValueCommand(
                            c.labelVi(),
                            c.labelEn(),
                            c.description(),
                            parentId,
                            c.sortOrder(),
                            c.active(),
                            c.effectiveFrom(),
                            c.effectiveTo(),
                            c.attributes()));
        }
        return new ImportOutcome(parsed.size(), List.of());
    }
}
