package com.vsp.catalog.calendar.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;

/**
 * Immutable, cacheable view of one working calendar. Resolution order of a day (from the catalog DDL):
 * {@code working_day_override} → {@code holiday} → {@code working_calendar.work_days}.
 */
public record CalendarSnapshot(
        String code,
        String name,
        String timezone,
        Set<Integer> workDays,
        Map<LocalDate, HolidayEntry> holidays,
        Map<LocalDate, OverrideEntry> overrides) {

    /** Longest span a single query may scan (≈ 10 years). */
    public static final int MAX_SCAN_DAYS = 3_660;

    public record HolidayEntry(String name, HolidayType type, LocalTime cutoffTime) {}

    public record OverrideEntry(boolean working, String reason) {}

    public CalendarSnapshot {
        workDays = Set.copyOf(workDays);
        holidays = Map.copyOf(holidays);
        overrides = Map.copyOf(overrides);
    }

    public DayResolution resolve(LocalDate date) {
        OverrideEntry override = overrides.get(date);
        if (override != null) {
            DayKind kind = override.working() ? DayKind.MAKEUP_WORKING_DAY : DayKind.EXTRA_DAY_OFF;
            return new DayResolution(date, kind.working(), kind, override.reason(), null);
        }
        HolidayEntry holiday = holidays.get(date);
        if (holiday != null) {
            return holiday.type() == HolidayType.HALF_DAY
                    ? new DayResolution(date, true, DayKind.HALF_DAY, holiday.name(), holiday.cutoffTime())
                    : new DayResolution(date, false, DayKind.HOLIDAY, holiday.name(), null);
        }
        boolean working = workDays.contains(date.getDayOfWeek().getValue());
        return new DayResolution(date, working, working ? DayKind.WORKING_DAY : DayKind.WEEKLY_DAY_OFF, null, null);
    }

    public boolean isWorkingDay(LocalDate date) {
        return resolve(date).working();
    }

    /**
     * The n-th working day after {@code from} ({@code forward}) or before it. With {@code includeStart}, {@code from}
     * itself counts as the first candidate.
     *
     * @throws IllegalStateException when no such day exists within {@link #MAX_SCAN_DAYS}
     */
    public LocalDate nthWorkingDay(LocalDate from, int n, boolean forward, boolean includeStart) {
        if (n < 1) {
            throw new IllegalArgumentException("n must be >= 1");
        }
        int step = forward ? 1 : -1;
        LocalDate day = includeStart ? from : from.plusDays(step);
        int found = 0;
        for (int i = 0; i < MAX_SCAN_DAYS; i++, day = day.plusDays(step)) {
            if (isWorkingDay(day) && ++found == n) {
                return day;
            }
        }
        throw new IllegalStateException("No working day found within " + MAX_SCAN_DAYS + " days");
    }

    /** Working days in [{@code from}, {@code to}] (both inclusive). */
    public int countWorkingDays(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("to must not be before from");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_SCAN_DAYS) {
            throw new IllegalArgumentException("range must not exceed " + MAX_SCAN_DAYS + " days");
        }
        int count = 0;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (isWorkingDay(d)) {
                count++;
            }
        }
        return count;
    }
}
