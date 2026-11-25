package com.vsp.catalog.reference.adapter.in.importing;

import com.vsp.catalog.reference.application.ReferenceAdminService;
import com.vsp.catalog.reference.application.ReferenceCommands.BankCmd;
import com.vsp.catalog.shared.csv.CsvRow;
import com.vsp.catalog.shared.csv.CsvValues;
import com.vsp.catalog.shared.security.CatalogPermissions;
import com.vsp.catalog.shared.spi.ImportHandler;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** CSV: {@code code,short_name,name_vi,name_en,napas_bin,citad_code,swift_code,sort_order,is_active}; upsert by code. */
@Component
class BankImportHandler implements ImportHandler {

    private final ReferenceAdminService admin;

    BankImportHandler(ReferenceAdminService admin) {
        this.admin = admin;
    }

    @Override
    public String target() {
        return "BANK";
    }

    @Override
    public String requiredPermission() {
        return CatalogPermissions.REFERENCE_MANAGE;
    }

    @Override
    public List<String> requiredColumns() {
        return List.of("code", "short_name", "name_vi");
    }

    @Override
    public List<String> columns() {
        return List.of(
                "code",
                "short_name",
                "name_vi",
                "name_en",
                "napas_bin",
                "citad_code",
                "swift_code",
                "sort_order",
                "is_active");
    }

    @Override
    public ImportOutcome apply(List<CsvRow> rows) {
        List<RowError> errors = new ArrayList<>();
        Map<String, BankCmd> parsed = new LinkedHashMap<>();
        Set<String> bins = new HashSet<>();
        Set<String> citads = new HashSet<>();
        for (CsvRow row : rows) {
            CsvValues v = new CsvValues(row, errors);
            String code = v.required("code");
            String shortName = v.required("short_name");
            String nameVi = v.required("name_vi");
            String bin = v.optional("napas_bin");
            String citad = v.optional("citad_code");
            String swift = v.optional("swift_code");
            if (code != null && !code.matches("^[A-Z0-9_]{2,20}$")) {
                v.error("code", "must match [A-Z0-9_]{2,20}");
            }
            if (bin != null && (!bin.matches("^[0-9]{6,8}$") || !bins.add(bin))) {
                v.error("napas_bin", "must be 6-8 digits and unique in file");
            }
            if (citad != null && (!citad.matches("^[0-9]{8,12}$") || !citads.add(citad))) {
                v.error("citad_code", "must be 8-12 digits and unique in file");
            }
            if (swift != null && !swift.matches("^[A-Za-z]{6}[A-Za-z0-9]{2}([A-Za-z0-9]{3})?$")) {
                v.error("swift_code", "invalid BIC");
            }
            int sort = v.integer("sort_order", 0);
            boolean active = v.bool("is_active", true);
            if (code != null && parsed.containsKey(code)) {
                v.error("code", "duplicated in file");
            } else if (code != null && shortName != null && nameVi != null) {
                parsed.put(
                        code, new BankCmd(shortName, nameVi, v.optional("name_en"), bin, citad, swift, sort, active));
            }
        }
        if (!errors.isEmpty()) {
            return ImportOutcome.failed(errors);
        }
        parsed.forEach(admin::upsertBank);
        return new ImportOutcome(parsed.size(), List.of());
    }
}
