package com.vsp.catalog.shared.infra;

/** L1 (Caffeine) cache names; the same names prefix the L2 Redis keys ({@code catalog:snap:<name>:<key>}). */
public final class CacheNames {
    /** key = catalog type code, value = items snapshot of that type. */
    public static final String CATALOG_ITEMS = "catalogItems";
    /** key = "*", value = list of lookup types. */
    public static final String LOOKUP_TYPES = "lookupTypes";
    /** key = calendar code, value = calendar snapshot (work days, holidays, overrides). */
    public static final String CALENDARS = "calendars";
    /** key = reference set (COUNTRY, CURRENCY, BANK, ADMIN_UNIT), value = typed list. */
    public static final String REFERENCE = "reference";
    /** key = "*", value = all settings. */
    public static final String SETTINGS = "settings";

    public static final String ALL_KEY = "_all";

    private CacheNames() {}
}
