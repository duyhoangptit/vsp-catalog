package com.vsp.catalog.calendar.domain;

/** Why a day is (non-)working, in resolution order: override, holiday, weekly work days. */
public enum DayKind {
    MAKEUP_WORKING_DAY(true),
    EXTRA_DAY_OFF(false),
    HOLIDAY(false),
    HALF_DAY(true),
    WORKING_DAY(true),
    WEEKLY_DAY_OFF(false);

    private final boolean working;

    DayKind(boolean working) {
        this.working = working;
    }

    public boolean working() {
        return working;
    }
}
