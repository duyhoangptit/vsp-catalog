package com.vsp.catalog.reference.adapter.in.importing;

import com.vsp.catalog.reference.application.ReferenceAdminService;
import com.vsp.catalog.reference.application.ReferenceCommands.AdminUnitCmd;
import com.vsp.catalog.shared.csv.CsvRow;
import com.vsp.catalog.shared.csv.CsvValues;
import com.vsp.catalog.shared.security.CatalogPermissions;
import com.vsp.catalog.shared.spi.ImportHandler;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * CSV: {@code code,level,unit_type,parent_code,name_vi,name_en,effective_from,effective_to,sort_order,is_active}.
 * Upsert by code. Provinces are applied before wards, so one file can carry both.
 */
@Component
class AdminUnitImportHandler implements ImportHandler {

    private final ReferenceAdminService admin;

    AdminUnitImportHandler(ReferenceAdminService admin) {
        this.admin = admin;
    }

    @Override
    public String target() {
        return "ADMIN_UNIT";
    }

    @Override
    public String requiredPermission() {
        return CatalogPermissions.REFERENCE_MANAGE;
    }

    @Override
    public List<String> requiredColumns() {
        return List.of("code", "level", "unit_type", "name_vi");
    }

    @Override
    public List<String> columns() {
        return List.of(
                "code",
                "level",
                "unit_type",
                "parent_code",
                "name_vi",
                "name_en",
                "effective_from",
                "effective_to",
                "sort_order",
                "is_active");
    }

    private record Parsed(String code, String level, AdminUnitCmd cmd) {}

    @Override
    public ImportOutcome apply(List<CsvRow> rows) {
        List<RowError> errors = new ArrayList<>();
        List<Parsed> provinces = new ArrayList<>();
        List<Parsed> wards = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CsvRow row : rows) {
            CsvValues v = new CsvValues(row, errors);
            String code = v.required("code");
            String level = v.required("level");
            String unitType = v.required("unit_type");
            String nameVi = v.required("name_vi");
            if (code != null && !code.matches("^[0-9]{2,10}$")) {
                v.error("code", "must be 2-10 digits");
            }
            if (code != null && !seen.add(code)) {
                v.error("code", "duplicated in file");
            }
            level = level == null ? null : level.toUpperCase(Locale.ROOT);
            if (level != null
                    && !level.equals(ReferenceAdminService.PROVINCE)
                    && !level.equals(ReferenceAdminService.WARD)) {
                v.error("level", "must be PROVINCE or WARD");
            }
            LocalDate from = v.date("effective_from", false);
            LocalDate to = v.date("effective_to", false);
            int sort = v.integer("sort_order", 0);
            boolean active = v.bool("is_active", true);
            if (code != null && level != null && unitType != null && nameVi != null) {
                Parsed p = new Parsed(
                        code,
                        level,
                        new AdminUnitCmd(
                                unitType.toUpperCase(Locale.ROOT),
                                v.optional("parent_code"),
                                nameVi,
                                v.optional("name_en"),
                                from,
                                to,
                                sort,
                                active));
                (ReferenceAdminService.PROVINCE.equals(level) ? provinces : wards).add(p);
            }
        }
        if (!errors.isEmpty()) {
            return ImportOutcome.failed(errors);
        }
        // per-row domain rules (unit_type per level, parent exists) are enforced by the service; a violation aborts
        // the whole import transaction and is reported on the job
        provinces.forEach(p -> admin.upsertAdminUnit(p.code(), p.level(), p.cmd()));
        wards.forEach(p -> admin.upsertAdminUnit(p.code(), p.level(), p.cmd()));
        return new ImportOutcome(provinces.size() + wards.size(), List.of());
    }
}
