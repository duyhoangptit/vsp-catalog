package com.vsp.catalog.calendar.adapter.out.persistence;

import com.vsp.catalog.calendar.domain.HolidayType;
import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "holiday")
@SQLRestriction("is_deleted = false")
public class HolidayEntity extends AuditableEntity {

    @Column(name = "calendar_id", nullable = false, updatable = false)
    private Long calendarId;

    @Column(name = "holiday_date", nullable = false)
    private LocalDate holidayDate;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "holiday_type", nullable = false)
    private HolidayType holidayType;

    @Column(name = "cutoff_time")
    private LocalTime cutoffTime;

    protected HolidayEntity() {}

    public HolidayEntity(Long calendarId, LocalDate holidayDate, String name, HolidayType type, LocalTime cutoff) {
        this.calendarId = calendarId;
        update(holidayDate, name, type, cutoff);
    }

    public final void update(LocalDate holidayDate, String name, HolidayType type, LocalTime cutoff) {
        this.holidayDate = holidayDate;
        this.name = name;
        this.holidayType = type;
        this.cutoffTime = cutoff;
    }

    public Long getCalendarId() {
        return calendarId;
    }

    public LocalDate getHolidayDate() {
        return holidayDate;
    }

    public String getName() {
        return name;
    }

    public HolidayType getHolidayType() {
        return holidayType;
    }

    public LocalTime getCutoffTime() {
        return cutoffTime;
    }
}
