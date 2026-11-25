package com.vsp.catalog.calendar.application;

import com.vsp.catalog.calendar.adapter.out.persistence.HolidayEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.HolidayRepository;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingCalendarEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingCalendarRepository;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingDayOverrideEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingDayOverrideRepository;
import com.vsp.catalog.calendar.domain.CalendarSnapshot;
import com.vsp.catalog.calendar.domain.CalendarSnapshot.HolidayEntry;
import com.vsp.catalog.calendar.domain.CalendarSnapshot.OverrideEntry;
import com.vsp.catalog.calendar.domain.DayResolution;
import com.vsp.catalog.calendar.domain.WorkDays;
import com.vsp.catalog.shared.infra.CacheNames;
import com.vsp.catalog.shared.infra.SnapshotCache;
import com.vsp.catalog.shared.web.CatalogException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

/** Read side: every answer comes from the cached {@link CalendarSnapshot}. */
@Service
public class CalendarQueryService {

    private static final TypeReference<CalendarSnapshot> SNAPSHOT = new TypeReference<>() {};

    private final WorkingCalendarRepository calendars;
    private final HolidayRepository holidays;
    private final WorkingDayOverrideRepository overrides;
    private final SnapshotCache cache;
    private final Clock clock;

    public CalendarQueryService(
            WorkingCalendarRepository calendars,
            HolidayRepository holidays,
            WorkingDayOverrideRepository overrides,
            SnapshotCache cache,
            Clock clock) {
        this.calendars = calendars;
        this.holidays = holidays;
        this.overrides = overrides;
        this.cache = cache;
        this.clock = clock;
    }

    public CalendarSnapshot snapshot(String code) {
        return cache.get(CacheNames.CALENDARS, code, SNAPSHOT, () -> load(code));
    }

    @Transactional(readOnly = true)
    public List<WorkingCalendarEntity> listCalendars() {
        return calendars.findAllByOrderByCodeAsc();
    }

    public DayResolution resolve(String code, LocalDate date) {
        return snapshot(code).resolve(date);
    }

    /** "Today" in the calendar's own time zone. */
    public LocalDate today(String code) {
        return LocalDate.now(clock.withZone(ZoneId.of(snapshot(code).timezone())));
    }

    public LocalDate nthWorkingDay(String code, LocalDate from, int n, boolean forward, boolean includeStart) {
        if (n < 1 || n > 1000) {
            throw CatalogException.field("n", "must be between 1 and 1000");
        }
        try {
            return snapshot(code).nthWorkingDay(from, n, forward, includeStart);
        } catch (IllegalStateException e) {
            throw CatalogException.field("n", e.getMessage());
        }
    }

    public int countWorkingDays(String code, LocalDate from, LocalDate to) {
        try {
            return snapshot(code).countWorkingDays(from, to);
        } catch (IllegalArgumentException e) {
            throw CatalogException.field("to", e.getMessage());
        }
    }

    CalendarSnapshot load(String code) {
        WorkingCalendarEntity cal =
                calendars.findByCode(code).orElseThrow(() -> CatalogException.notFound("Calendar", code));
        Map<LocalDate, HolidayEntry> h = new HashMap<>();
        for (HolidayEntity e : holidays.findByCalendarId(cal.getId())) {
            h.put(e.getHolidayDate(), new HolidayEntry(e.getName(), e.getHolidayType(), e.getCutoffTime()));
        }
        Map<LocalDate, OverrideEntry> o = new HashMap<>();
        for (WorkingDayOverrideEntity e : overrides.findByCalendarId(cal.getId())) {
            o.put(e.getOverrideDate(), new OverrideEntry(e.isWorking(), e.getReason()));
        }
        return new CalendarSnapshot(
                cal.getCode(), cal.getName(), cal.getTimezone(), WorkDays.parse(cal.getWorkDays()), h, o);
    }
}
