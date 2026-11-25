package com.vsp.catalog.calendar.adapter.in.web;

import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.CalendarView;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.HolidayItem;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.WorkingDayAnswer;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.WorkingDayCount;
import com.vsp.catalog.calendar.application.CalendarQueryService;
import com.vsp.catalog.calendar.domain.CalendarSnapshot;
import com.vsp.catalog.calendar.domain.DayResolution;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Working-day questions for UIs and services. Dates are local dates in the calendar's time zone. */
@RestController
@RequestMapping("/api/v1/calendars")
class CalendarController {

    private final CalendarQueryService query;

    CalendarController(CalendarQueryService query) {
        this.query = query;
    }

    @GetMapping
    List<CalendarView> list() {
        return query.listCalendars().stream().map(CalendarView::of).toList();
    }

    @GetMapping("/{code}/days/{date}")
    DayResolution day(
            @PathVariable String code, @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return query.resolve(code, date);
    }

    @GetMapping("/{code}/today")
    DayResolution today(@PathVariable String code) {
        return query.resolve(code, query.today(code));
    }

    @GetMapping("/{code}/next-working-day")
    WorkingDayAnswer next(
            @PathVariable String code,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(defaultValue = "1") int n,
            @RequestParam(name = "include_start", defaultValue = "false") boolean includeStart) {
        LocalDate start = from == null ? query.today(code) : from;
        return new WorkingDayAnswer(code, start, n, query.nthWorkingDay(code, start, n, true, includeStart));
    }

    @GetMapping("/{code}/previous-working-day")
    WorkingDayAnswer previous(
            @PathVariable String code,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(defaultValue = "1") int n,
            @RequestParam(name = "include_start", defaultValue = "false") boolean includeStart) {
        LocalDate start = from == null ? query.today(code) : from;
        return new WorkingDayAnswer(code, start, n, query.nthWorkingDay(code, start, n, false, includeStart));
    }

    /** Working days in [from, to], both inclusive. */
    @GetMapping("/{code}/working-days")
    WorkingDayCount count(
            @PathVariable String code,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        int working = query.countWorkingDays(code, from, to);
        int total = (int) ChronoUnit.DAYS.between(from, to) + 1;
        return new WorkingDayCount(code, from, to, working, total - working);
    }

    @GetMapping("/{code}/holidays")
    List<HolidayItem> holidays(@PathVariable String code, @RequestParam(required = false) Integer year) {
        int y = year == null ? query.today(code).getYear() : year;
        CalendarSnapshot snap = query.snapshot(code);
        return snap.holidays().entrySet().stream()
                .filter(e -> e.getKey().getYear() == y)
                .sorted(java.util.Map.Entry.comparingByKey(Comparator.naturalOrder()))
                .map(e -> new HolidayItem(
                        e.getKey(),
                        e.getValue().name(),
                        e.getValue().type(),
                        e.getValue().cutoffTime()))
                .toList();
    }
}
