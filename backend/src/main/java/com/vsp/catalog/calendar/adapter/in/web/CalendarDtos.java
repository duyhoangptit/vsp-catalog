package com.vsp.catalog.calendar.adapter.in.web;

import com.vsp.catalog.calendar.adapter.out.persistence.HolidayEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingCalendarEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingDayOverrideEntity;
import com.vsp.catalog.calendar.domain.HolidayType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

final class CalendarDtos {

    private CalendarDtos() {}

    record CalendarView(
            Long id,
            String code,
            String name,
            String timezone,
            String workDays,
            long version,
            Instant updatedAt,
            String updatedBy) {
        static CalendarView of(WorkingCalendarEntity e) {
            return new CalendarView(
                    e.getId(),
                    e.getCode(),
                    e.getName(),
                    e.getTimezone(),
                    e.getWorkDays(),
                    e.getVersion(),
                    e.getUpdatedAt(),
                    e.getUpdatedBy());
        }
    }

    record CreateCalendar(
            @NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,49}$")
            String code,

            @Size(max = 150) String name,
            @NotBlank @Size(max = 50) String timezone,
            @NotBlank String workDays) {}

    record UpdateCalendar(
            @NotNull Long version,
            @Size(max = 150) String name,
            @NotBlank @Size(max = 50) String timezone,
            @NotBlank String workDays) {}

    record HolidayView(
            Long id,
            Long calendarId,
            LocalDate holidayDate,
            String name,
            HolidayType holidayType,
            LocalTime cutoffTime,
            long version,
            Instant updatedAt,
            String updatedBy) {
        static HolidayView of(HolidayEntity e) {
            return new HolidayView(
                    e.getId(),
                    e.getCalendarId(),
                    e.getHolidayDate(),
                    e.getName(),
                    e.getHolidayType(),
                    e.getCutoffTime(),
                    e.getVersion(),
                    e.getUpdatedAt(),
                    e.getUpdatedBy());
        }
    }

    record HolidayRequest(
            Long version,
            @NotNull LocalDate holidayDate,
            @NotBlank @Size(max = 150) String name,
            HolidayType holidayType,
            LocalTime cutoffTime) {
        HolidayType typeOrDefault() {
            return holidayType == null ? HolidayType.FULL_DAY : holidayType;
        }
    }

    record OverrideView(
            Long id,
            Long calendarId,
            LocalDate overrideDate,
            boolean working,
            String reason,
            long version,
            Instant updatedAt,
            String updatedBy) {
        static OverrideView of(WorkingDayOverrideEntity e) {
            return new OverrideView(
                    e.getId(),
                    e.getCalendarId(),
                    e.getOverrideDate(),
                    e.isWorking(),
                    e.getReason(),
                    e.getVersion(),
                    e.getUpdatedAt(),
                    e.getUpdatedBy());
        }
    }

    record DayOverrideRequest(
            Long version,
            @NotNull LocalDate overrideDate,
            @NotNull Boolean working,
            @Size(max = 200) String reason) {}

    record WorkingDayCount(String calendar, LocalDate from, LocalDate to, int workingDays, int nonWorkingDays) {}

    record WorkingDayAnswer(String calendar, LocalDate from, int n, LocalDate date) {}

    record HolidayItem(LocalDate date, String name, HolidayType holidayType, LocalTime cutoffTime) {}
}
