package com.vsp.catalog.calendar.domain;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** {@code work_days} column: comma separated ISO days, 1 = Monday .. 7 = Sunday. */
public final class WorkDays {

    private WorkDays() {}

    public static Set<Integer> parse(String value) {
        if (value == null || !value.matches("^[1-7](,[1-7]){0,6}$")) {
            throw new IllegalArgumentException("work_days must look like 1,2,3,4,5 (1=Mon..7=Sun)");
        }
        Set<Integer> days =
                Arrays.stream(value.split(",")).map(Integer::valueOf).collect(Collectors.toCollection(TreeSet::new));
        if (days.size() != value.split(",").length) {
            throw new IllegalArgumentException("work_days must not repeat a day");
        }
        return days;
    }

    public static String format(Set<Integer> days) {
        return new TreeSet<>(days).stream().map(String::valueOf).collect(Collectors.joining(","));
    }
}
