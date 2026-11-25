package com.vsp.catalog.calendar.domain;

public enum HolidayType {
    /** No work the whole day. */
    FULL_DAY,
    /** Working day that ends at {@code cutoff_time}. */
    HALF_DAY
}
