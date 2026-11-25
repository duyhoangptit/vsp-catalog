package com.vsp.catalog.calendar.adapter.in.web;

import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.CalendarView;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.CreateCalendar;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.DayOverrideRequest;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.HolidayRequest;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.HolidayView;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.OverrideView;
import com.vsp.catalog.calendar.adapter.in.web.CalendarDtos.UpdateCalendar;
import com.vsp.catalog.calendar.application.CalendarAdminService;
import com.vsp.catalog.shared.web.CatalogException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
class CalendarAdminController {

    private final CalendarAdminService admin;

    CalendarAdminController(CalendarAdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/calendars/{id}")
    CalendarView get(@PathVariable long id) {
        return CalendarView.of(admin.getCalendar(id));
    }

    @PostMapping("/calendars")
    @ResponseStatus(HttpStatus.CREATED)
    CalendarView create(@Valid @RequestBody CreateCalendar req) {
        return CalendarView.of(admin.createCalendar(req.code(), req.name(), req.timezone(), req.workDays()));
    }

    @PutMapping("/calendars/{id}")
    CalendarView update(@PathVariable long id, @Valid @RequestBody UpdateCalendar req) {
        return CalendarView.of(admin.updateCalendar(id, req.version(), req.name(), req.timezone(), req.workDays()));
    }

    @DeleteMapping("/calendars/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, @RequestParam long version) {
        admin.deleteCalendar(id, version);
    }

    @GetMapping("/calendars/{calendarId}/holidays")
    List<HolidayView> holidays(@PathVariable long calendarId, @RequestParam int year) {
        return admin.listHolidays(calendarId, year).stream()
                .map(HolidayView::of)
                .toList();
    }

    @PostMapping("/calendars/{calendarId}/holidays")
    @ResponseStatus(HttpStatus.CREATED)
    HolidayView createHoliday(@PathVariable long calendarId, @Valid @RequestBody HolidayRequest req) {
        return HolidayView.of(
                admin.createHoliday(calendarId, req.holidayDate(), req.name(), req.typeOrDefault(), req.cutoffTime()));
    }

    @PutMapping("/holidays/{id}")
    HolidayView updateHoliday(@PathVariable long id, @Valid @RequestBody HolidayRequest req) {
        return HolidayView.of(admin.updateHoliday(
                id,
                requireVersion(req.version()),
                req.holidayDate(),
                req.name(),
                req.typeOrDefault(),
                req.cutoffTime()));
    }

    @DeleteMapping("/holidays/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteHoliday(@PathVariable long id, @RequestParam long version) {
        admin.deleteHoliday(id, version);
    }

    @GetMapping("/calendars/{calendarId}/overrides")
    List<OverrideView> overrides(@PathVariable long calendarId, @RequestParam int year) {
        return admin.listOverrides(calendarId, year).stream()
                .map(OverrideView::of)
                .toList();
    }

    @PostMapping("/calendars/{calendarId}/overrides")
    @ResponseStatus(HttpStatus.CREATED)
    OverrideView createOverride(@PathVariable long calendarId, @Valid @RequestBody DayOverrideRequest req) {
        return OverrideView.of(admin.createOverride(calendarId, req.overrideDate(), req.working(), req.reason()));
    }

    @PutMapping("/overrides/{id}")
    OverrideView updateOverride(@PathVariable long id, @Valid @RequestBody DayOverrideRequest req) {
        return OverrideView.of(admin.updateOverride(
                id, requireVersion(req.version()), req.overrideDate(), req.working(), req.reason()));
    }

    @DeleteMapping("/overrides/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteOverride(@PathVariable long id, @RequestParam long version) {
        admin.deleteOverride(id, version);
    }

    private static long requireVersion(Long version) {
        if (version == null) {
            throw CatalogException.field("version", "is required");
        }
        return version;
    }
}
