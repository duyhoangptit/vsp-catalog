package com.vsp.catalog.shared.security;

import java.util.List;

/**
 * Permissions of the identity application {@code catalog} (identity migration V202611231000), carried in the JWT
 * claim {@code perms}. Reads need only a valid token; these guard writes and non-public data.
 */
public final class CatalogPermissions {

    public static final String LOOKUP_MANAGE = "catalog.lookup.manage";
    public static final String CALENDAR_MANAGE = "catalog.calendar.manage";
    public static final String REFERENCE_MANAGE = "catalog.reference.manage";
    public static final String SETTING_VIEW = "catalog.setting.view";
    public static final String SETTING_MANAGE = "catalog.setting.manage";
    /** Plus the manage permission of the imported data (see {@code ImportHandler#requiredPermission}). */
    public static final String IMPORT_EXECUTE = "catalog.import.execute";

    public static final String CLOCK_MANAGE = "catalog.clock.manage";

    public static final List<String> ALL = List.of(
            LOOKUP_MANAGE,
            CALENDAR_MANAGE,
            REFERENCE_MANAGE,
            SETTING_VIEW,
            SETTING_MANAGE,
            IMPORT_EXECUTE,
            CLOCK_MANAGE);

    private CatalogPermissions() {}
}
