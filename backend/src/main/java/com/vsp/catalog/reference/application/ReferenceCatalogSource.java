package com.vsp.catalog.reference.application;

import com.vsp.catalog.shared.spi.CatalogItem;
import com.vsp.catalog.shared.spi.CatalogItemSource;
import com.vsp.catalog.shared.spi.CatalogTypeInfo;
import com.vsp.catalog.shared.spi.ReservedTypes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Exposes the typed reference tables as catalog types COUNTRY, CURRENCY, BANK, PROVINCE, WARD. */
@Component
class ReferenceCatalogSource implements CatalogItemSource {

    private static final List<CatalogTypeInfo> TYPES = List.of(
            new CatalogTypeInfo(ReservedTypes.COUNTRY, "Quốc gia (ISO 3166-1)", "REFERENCE", null),
            new CatalogTypeInfo(ReservedTypes.CURRENCY, "Tiền tệ (ISO 4217)", "REFERENCE", null),
            new CatalogTypeInfo(ReservedTypes.BANK, "Ngân hàng", "REFERENCE", null),
            new CatalogTypeInfo(ReservedTypes.PROVINCE, "Tỉnh / Thành phố", "REFERENCE", null),
            new CatalogTypeInfo(ReservedTypes.WARD, "Phường / Xã / Đặc khu", "REFERENCE", ReservedTypes.PROVINCE));

    private final ReferenceQueryService query;

    ReferenceCatalogSource(ReferenceQueryService query) {
        this.query = query;
    }

    @Override
    public boolean supports(String type) {
        return ReservedTypes.ALL.contains(type);
    }

    @Override
    public List<CatalogTypeInfo> types() {
        return TYPES;
    }

    @Override
    public List<CatalogItem> load(String type) {
        return switch (type) {
            case ReservedTypes.COUNTRY ->
                query.countries().stream()
                        .map(c -> new CatalogItem(
                                c.code(),
                                c.nameVi(),
                                c.nameEn(),
                                null,
                                null,
                                c.sortOrder(),
                                c.active(),
                                null,
                                null,
                                attrs(
                                        "alpha3",
                                        c.alpha3(),
                                        "numeric_code",
                                        c.numericCode(),
                                        "phone_code",
                                        c.phoneCode())))
                        .toList();
            case ReservedTypes.CURRENCY ->
                query.currencies().stream()
                        .map(c -> new CatalogItem(
                                c.code(),
                                c.nameVi(),
                                c.nameEn(),
                                null,
                                null,
                                c.sortOrder(),
                                c.active(),
                                null,
                                null,
                                attrs(
                                        "symbol",
                                        c.symbol(),
                                        "minor_unit",
                                        c.minorUnit(),
                                        "numeric_code",
                                        c.numericCode())))
                        .toList();
            case ReservedTypes.BANK ->
                query.banks().stream()
                        .map(b -> new CatalogItem(
                                b.code(),
                                b.nameVi(),
                                b.nameEn(),
                                null,
                                null,
                                b.sortOrder(),
                                b.active(),
                                null,
                                null,
                                attrs(
                                        "short_name",
                                        b.shortName(),
                                        "napas_bin",
                                        b.napasBin(),
                                        "citad_code",
                                        b.citadCode(),
                                        "swift_code",
                                        b.swiftCode(),
                                        "has_logo",
                                        b.hasLogo())))
                        .toList();
            case ReservedTypes.PROVINCE, ReservedTypes.WARD ->
                query.adminUnits().stream()
                        .filter(u -> u.level().equals(type))
                        .map(u -> new CatalogItem(
                                u.code(),
                                u.nameVi(),
                                u.nameEn(),
                                u.parentCode() == null ? null : ReservedTypes.PROVINCE,
                                u.parentCode(),
                                u.sortOrder(),
                                u.active(),
                                u.effectiveFrom(),
                                u.effectiveTo(),
                                attrs("unit_type", u.unitType())))
                        .toList();
            default -> throw new IllegalArgumentException("Unsupported type " + type);
        };
    }

    /** Key/value pairs, skipping null values. */
    private static Map<String, Object> attrs(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            if (kv[i + 1] != null) {
                m.put((String) kv[i], kv[i + 1]);
            }
        }
        return m;
    }
}
