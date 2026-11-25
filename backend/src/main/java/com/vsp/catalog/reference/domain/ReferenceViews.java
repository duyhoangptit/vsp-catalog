package com.vsp.catalog.reference.domain;

import java.time.LocalDate;

/** Cacheable read models of the reference tables. */
public final class ReferenceViews {

    private ReferenceViews() {}

    public record Country(
            Long id,
            String code,
            String alpha3,
            String numericCode,
            String nameVi,
            String nameEn,
            String phoneCode,
            int sortOrder,
            boolean active,
            long version) {}

    public record Currency(
            Long id,
            String code,
            String numericCode,
            String nameVi,
            String nameEn,
            String symbol,
            int minorUnit,
            int sortOrder,
            boolean active,
            long version) {}

    public record Bank(
            Long id,
            String code,
            String shortName,
            String nameVi,
            String nameEn,
            String napasBin,
            String citadCode,
            String swiftCode,
            boolean hasLogo,
            int sortOrder,
            boolean active,
            long version) {}

    /** {@code parentCode} = province code of a ward. */
    public record AdminUnit(
            Long id,
            String code,
            String level,
            String unitType,
            Long parentId,
            String parentCode,
            String nameVi,
            String nameEn,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            int sortOrder,
            boolean active,
            long version) {

        public boolean isAvailableOn(LocalDate day) {
            return active
                    && (effectiveFrom == null || !day.isBefore(effectiveFrom))
                    && (effectiveTo == null || !day.isAfter(effectiveTo));
        }
    }
}
