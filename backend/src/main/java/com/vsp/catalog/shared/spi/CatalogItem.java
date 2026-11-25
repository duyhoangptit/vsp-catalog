package com.vsp.catalog.shared.spi;

import java.time.LocalDate;
import java.util.Map;

/**
 * One dropdown entry in the unified catalog API, whatever table it comes from.
 *
 * @param parentType catalog type of the parent (cascading dropdowns), null when top level
 * @param attributes type-specific extras (e.g. {@code napas_bin} of a bank)
 */
public record CatalogItem(
        String code,
        String labelVi,
        String labelEn,
        String parentType,
        String parentCode,
        int sortOrder,
        boolean active,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        Map<String, Object> attributes) {

    public CatalogItem {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
    }

    /** Active and inside its effective window on {@code day}. */
    public boolean isAvailableOn(LocalDate day) {
        return active
                && (effectiveFrom == null || !day.isBefore(effectiveFrom))
                && (effectiveTo == null || !day.isAfter(effectiveTo));
    }
}
