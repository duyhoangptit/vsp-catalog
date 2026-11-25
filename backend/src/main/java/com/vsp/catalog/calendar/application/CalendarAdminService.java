package com.vsp.catalog.calendar.application;

import com.vsp.catalog.calendar.adapter.out.persistence.HolidayEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.HolidayRepository;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingCalendarEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingCalendarRepository;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingDayOverrideEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingDayOverrideRepository;
import com.vsp.catalog.calendar.domain.HolidayType;
import com.vsp.catalog.calendar.domain.WorkDays;
import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.infra.CacheNames;
import com.vsp.catalog.shared.infra.SnapshotCache;
import com.vsp.catalog.shared.web.CatalogException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Write side for calendars, holidays and overrides; every change evicts the calendar snapshot after commit. */
@Service
@Transactional
public class CalendarAdminService {

    private final WorkingCalendarRepository calendars;
    private final HolidayRepository holidays;
    private final WorkingDayOverrideRepository overrides;
    private final SnapshotCache cache;

    public CalendarAdminService(
            WorkingCalendarRepository calendars,
            HolidayRepository holidays,
            WorkingDayOverrideRepository overrides,
            SnapshotCache cache) {
        this.calendars = calendars;
        this.holidays = holidays;
        this.overrides = overrides;
        this.cache = cache;
    }

    // ── calendars ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public WorkingCalendarEntity getCalendar(long id) {
        return calendars.findById(id).orElseThrow(() -> CatalogException.notFound("Calendar", id));
    }

    @Transactional(readOnly = true)
    public WorkingCalendarEntity getCalendarByCode(String code) {
        return calendars.findByCode(code).orElseThrow(() -> CatalogException.notFound("Calendar", code));
    }

    public WorkingCalendarEntity createCalendar(String code, String name, String timezone, String workDays) {
        if (calendars.existsByCode(code)) {
            throw CatalogException.duplicate("Calendar", code);
        }
        WorkingCalendarEntity saved =
                calendars.save(new WorkingCalendarEntity(code, name, validZone(timezone), normalizeWorkDays(workDays)));
        cache.invalidate(CacheNames.CALENDARS, code);
        return saved;
    }

    public WorkingCalendarEntity updateCalendar(long id, long version, String name, String timezone, String workDays) {
        WorkingCalendarEntity cal = getCalendar(id);
        cal.checkVersion(version);
        cal.update(name, validZone(timezone), normalizeWorkDays(workDays));
        cache.invalidate(CacheNames.CALENDARS, cal.getCode());
        return calendars.saveAndFlush(cal);
    }

    public void deleteCalendar(long id, long version) {
        WorkingCalendarEntity cal = getCalendar(id);
        cal.checkVersion(version);
        if (holidays.existsByCalendarId(id) || overrides.existsByCalendarId(id)) {
            throw new CatalogException(ErrorCode.IN_USE, "Delete the holidays and overrides of the calendar first");
        }
        cal.markDeleted();
        calendars.saveAndFlush(cal);
        cache.invalidate(CacheNames.CALENDARS, cal.getCode());
    }

    // ── holidays ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<HolidayEntity> listHolidays(long calendarId, int year) {
        getCalendar(calendarId);
        return holidays.findByCalendarIdAndHolidayDateBetweenOrderByHolidayDateAsc(
                calendarId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    public HolidayEntity createHoliday(
            long calendarId, LocalDate date, String name, HolidayType type, LocalTime cutoff) {
        WorkingCalendarEntity cal = getCalendar(calendarId);
        checkHalfDay(type, cutoff);
        if (holidays.findByCalendarIdAndHolidayDate(calendarId, date).isPresent()) {
            throw CatalogException.duplicate("Holiday", date);
        }
        HolidayEntity saved = holidays.save(new HolidayEntity(calendarId, date, name, type, cutoff));
        cache.invalidate(CacheNames.CALENDARS, cal.getCode());
        return saved;
    }

    public HolidayEntity updateHoliday(
            long id, long version, LocalDate date, String name, HolidayType type, LocalTime cutoff) {
        HolidayEntity h = holidays.findById(id).orElseThrow(() -> CatalogException.notFound("Holiday", id));
        h.checkVersion(version);
        checkHalfDay(type, cutoff);
        holidays.findByCalendarIdAndHolidayDate(h.getCalendarId(), date)
                .filter(other -> !other.getId().equals(h.getId()))
                .ifPresent(other -> {
                    throw CatalogException.duplicate("Holiday", date);
                });
        h.update(date, name, type, cutoff);
        cache.invalidate(CacheNames.CALENDARS, getCalendar(h.getCalendarId()).getCode());
        return holidays.saveAndFlush(h);
    }

    public void deleteHoliday(long id, long version) {
        HolidayEntity h = holidays.findById(id).orElseThrow(() -> CatalogException.notFound("Holiday", id));
        h.checkVersion(version);
        h.markDeleted();
        holidays.saveAndFlush(h);
        cache.invalidate(CacheNames.CALENDARS, getCalendar(h.getCalendarId()).getCode());
    }

    /** Upsert by (calendar, date); used by the CSV import. */
    public void upsertHoliday(long calendarId, LocalDate date, String name, HolidayType type, LocalTime cutoff) {
        WorkingCalendarEntity cal = getCalendar(calendarId);
        HolidayEntity h = holidays.findByCalendarIdAndHolidayDate(calendarId, date)
                .orElseGet(() -> new HolidayEntity(calendarId, date, name, type, cutoff));
        h.update(date, name, type, cutoff);
        holidays.save(h);
        cache.invalidate(CacheNames.CALENDARS, cal.getCode());
    }

    // ── overrides ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<WorkingDayOverrideEntity> listOverrides(long calendarId, int year) {
        getCalendar(calendarId);
        return overrides.findByCalendarIdAndOverrideDateBetweenOrderByOverrideDateAsc(
                calendarId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    public WorkingDayOverrideEntity createOverride(long calendarId, LocalDate date, boolean working, String reason) {
        WorkingCalendarEntity cal = getCalendar(calendarId);
        if (overrides.findByCalendarIdAndOverrideDate(calendarId, date).isPresent()) {
            throw CatalogException.duplicate("Working day override", date);
        }
        WorkingDayOverrideEntity saved =
                overrides.save(new WorkingDayOverrideEntity(calendarId, date, working, reason));
        cache.invalidate(CacheNames.CALENDARS, cal.getCode());
        return saved;
    }

    public WorkingDayOverrideEntity updateOverride(
            long id, long version, LocalDate date, boolean working, String reason) {
        WorkingDayOverrideEntity o =
                overrides.findById(id).orElseThrow(() -> CatalogException.notFound("Working day override", id));
        o.checkVersion(version);
        overrides
                .findByCalendarIdAndOverrideDate(o.getCalendarId(), date)
                .filter(other -> !other.getId().equals(o.getId()))
                .ifPresent(other -> {
                    throw CatalogException.duplicate("Working day override", date);
                });
        o.update(date, working, reason);
        cache.invalidate(CacheNames.CALENDARS, getCalendar(o.getCalendarId()).getCode());
        return overrides.saveAndFlush(o);
    }

    public void deleteOverride(long id, long version) {
        WorkingDayOverrideEntity o =
                overrides.findById(id).orElseThrow(() -> CatalogException.notFound("Working day override", id));
        o.checkVersion(version);
        o.markDeleted();
        overrides.saveAndFlush(o);
        cache.invalidate(CacheNames.CALENDARS, getCalendar(o.getCalendarId()).getCode());
    }

    // ── validation ───────────────────────────────────────────────────────────

    static void checkHalfDay(HolidayType type, LocalTime cutoff) {
        if (type == HolidayType.HALF_DAY && cutoff == null) {
            throw CatalogException.field("cutoff_time", "is required for HALF_DAY");
        }
        if (type == HolidayType.FULL_DAY && cutoff != null) {
            throw CatalogException.field("cutoff_time", "must be empty for FULL_DAY");
        }
    }

    static String validZone(String timezone) {
        try {
            return ZoneId.of(timezone).getId();
        } catch (DateTimeException e) {
            throw CatalogException.field("timezone", "unknown time zone " + timezone);
        }
    }

    static String normalizeWorkDays(String workDays) {
        try {
            return WorkDays.format(WorkDays.parse(workDays));
        } catch (IllegalArgumentException e) {
            throw CatalogException.field("work_days", e.getMessage());
        }
    }
}
