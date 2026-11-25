package com.vsp.catalog.calendar.adapter.out.persistence;

import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "working_day_override")
@SQLRestriction("is_deleted = false")
public class WorkingDayOverrideEntity extends AuditableEntity {

    @Column(name = "calendar_id", nullable = false, updatable = false)
    private Long calendarId;

    @Column(name = "override_date", nullable = false)
    private LocalDate overrideDate;

    @Column(name = "is_working", nullable = false)
    private boolean working;

    @Column(name = "reason")
    private String reason;

    protected WorkingDayOverrideEntity() {}

    public WorkingDayOverrideEntity(Long calendarId, LocalDate overrideDate, boolean working, String reason) {
        this.calendarId = calendarId;
        update(overrideDate, working, reason);
    }

    public final void update(LocalDate overrideDate, boolean working, String reason) {
        this.overrideDate = overrideDate;
        this.working = working;
        this.reason = reason;
    }

    public Long getCalendarId() {
        return calendarId;
    }

    public LocalDate getOverrideDate() {
        return overrideDate;
    }

    public boolean isWorking() {
        return working;
    }

    public String getReason() {
        return reason;
    }
}
