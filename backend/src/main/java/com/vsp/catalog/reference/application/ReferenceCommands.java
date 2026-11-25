package com.vsp.catalog.reference.application;

import java.time.LocalDate;

/** Mutable fields of each reference table (business codes are immutable and passed separately). */
public final class ReferenceCommands {

    private ReferenceCommands() {}

    public record CountryCmd(
            String alpha3,
            String numericCode,
            String nameVi,
            String nameEn,
            String phoneCode,
            int sortOrder,
            boolean active) {}

    public record CurrencyCmd(
            String numericCode,
            String nameVi,
            String nameEn,
            String symbol,
            int minorUnit,
            int sortOrder,
            boolean active) {}

    public record BankCmd(
            String shortName,
            String nameVi,
            String nameEn,
            String napasBin,
            String citadCode,
            String swiftCode,
            int sortOrder,
            boolean active) {}

    /** {@code parentCode}: province code, required for wards, null for provinces. */
    public record AdminUnitCmd(
            String unitType,
            String parentCode,
            String nameVi,
            String nameEn,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            int sortOrder,
            boolean active) {}
}
