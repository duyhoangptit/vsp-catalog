package com.vsp.catalog.calendar.domain;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * @param name holiday name or override reason, when relevant
 * @param cutoffTime end of work on a {@link DayKind#HALF_DAY}
 */
public record DayResolution(LocalDate date, boolean working, DayKind kind, String name, LocalTime cutoffTime) {}
