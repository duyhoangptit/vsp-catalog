package com.vsp.catalog.lookup.application;

import java.time.LocalDate;
import java.util.Map;

/** Mutable fields of a lookup value; {@code parentId} null = top level. */
public record LookupValueCommand(
        String labelVi,
        String labelEn,
        String description,
        Long parentId,
        Integer sortOrder,
        Boolean active,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        Map<String, Object> attributes) {}
