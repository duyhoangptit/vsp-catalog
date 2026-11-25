package com.vsp.catalog.calendar.adapter.in.importing;

import com.vsp.catalog.calendar.adapter.out.persistence.WorkingCalendarEntity;
import com.vsp.catalog.calendar.adapter.out.persistence.WorkingCalendarRepository;
import com.vsp.catalog.calendar.application.CalendarAdminService;
import com.vsp.catalog.calendar.domain.HolidayType;
import com.vsp.catalog.shared.csv.CsvRow;
import com.vsp.catalog.shared.csv.CsvValues;
import com.vsp.catalog.shared.security.CatalogPermissions;
import com.vsp.catalog.shared.spi.ImportHandler;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** CSV: {@code calendar_code,holiday_date,name,holiday_type,cutoff_time}; upsert by (calendar, date). */
@Component
class HolidayImportHandler implements ImportHandler {

    private final WorkingCalendarRepository calendars;
    private final CalendarAdminService admin;

    HolidayImportHandler(WorkingCalendarRepository calendars, CalendarAdminService admin) {
        this.calendars = calendars;
        this.admin = admin;
    }

    @Override
    public String target() {
        return "HOLIDAY";
    }

    @Override
    public String requiredPermission() {
        return CatalogPermissions.CALENDAR_MANAGE;
    }

    @Override
    public List<String> requiredColumns() {
        return List.of("calendar_code", "holiday_date", "name");
    }

    @Override
    public List<String> columns() {
        return List.of("calendar_code", "holiday_date", "name", "holiday_type", "cutoff_time");
    }

    private record Parsed(long calendarId, LocalDate date, String name, HolidayType type, LocalTime cutoff) {}

    @Override
    public ImportOutcome apply(List<CsvRow> rows) {
        List<RowError> errors = new ArrayList<>();
        Map<String, Long> calendarIds = new HashMap<>();
        Set<String> seen = new HashSet<>();
        List<Parsed> parsed = new ArrayList<>();
        for (CsvRow row : rows) {
            CsvValues v = new CsvValues(row, errors);
            String code = v.required("calendar_code");
            LocalDate date = v.date("holiday_date", true);
            String name = v.required("name");
            if (name != null && name.length() > 150) {
                v.error("name", "must be at most 150 characters");
            }
            HolidayType type = HolidayType.FULL_DAY;
            String rawType = v.optional("holiday_type");
            if (rawType != null) {
                try {
                    type = HolidayType.valueOf(rawType.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    v.error("holiday_type", "must be FULL_DAY or HALF_DAY");
                }
            }
            LocalTime cutoff = v.time("cutoff_time");
            if (type == HolidayType.HALF_DAY && cutoff == null) {
                v.error("cutoff_time", "is required for HALF_DAY");
            }
            if (type == HolidayType.FULL_DAY && cutoff != null) {
                v.error("cutoff_time", "must be empty for FULL_DAY");
            }
            Long calendarId = null;
            if (code != null) {
                calendarId = calendarIds.computeIfAbsent(
                        code,
                        c -> calendars
                                .findByCode(c)
                                .map(WorkingCalendarEntity::getId)
                                .orElse(-1L));
                if (calendarId < 0) {
                    v.error("calendar_code", "unknown calendar " + code);
                }
            }
            if (code != null && date != null && !seen.add(code + "|" + date)) {
                v.error("holiday_date", "duplicated in file");
            }
            if (calendarId != null && calendarId >= 0 && date != null && name != null) {
                parsed.add(new Parsed(calendarId, date, name, type, cutoff));
            }
        }
        if (!errors.isEmpty()) {
            return ImportOutcome.failed(errors);
        }
        parsed.forEach(p -> admin.upsertHoliday(p.calendarId(), p.date(), p.name(), p.type(), p.cutoff()));
        return new ImportOutcome(parsed.size(), List.of());
    }
}
