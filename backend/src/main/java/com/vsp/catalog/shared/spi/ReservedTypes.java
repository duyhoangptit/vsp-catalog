package com.vsp.catalog.shared.spi;

import java.util.Set;

/** Catalog type codes backed by typed tables; they cannot be used as {@code lookup_type.code}. */
public final class ReservedTypes {
    public static final String COUNTRY = "COUNTRY";
    public static final String CURRENCY = "CURRENCY";
    public static final String BANK = "BANK";
    public static final String PROVINCE = "PROVINCE";
    public static final String WARD = "WARD";

    public static final Set<String> ALL = Set.of(COUNTRY, CURRENCY, BANK, PROVINCE, WARD);

    private ReservedTypes() {}
}
