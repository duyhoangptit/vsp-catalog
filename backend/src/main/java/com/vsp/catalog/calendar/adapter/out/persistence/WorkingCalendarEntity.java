package com.vsp.catalog.calendar.adapter.out.persistence;

import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "working_calendar")
@SQLRestriction("is_deleted = false")
public class WorkingCalendarEntity extends AuditableEntity {

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "name")
    private String name;

    @Column(name = "timezone", nullable = false)
    private String timezone;

    @Column(name = "work_days", nullable = false)
    private String workDays;

    protected WorkingCalendarEntity() {}

    public WorkingCalendarEntity(String code, String name, String timezone, String workDays) {
        this.code = code;
        update(name, timezone, workDays);
    }

    public final void update(String name, String timezone, String workDays) {
        this.name = name;
        this.timezone = timezone;
        this.workDays = workDays;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getTimezone() {
        return timezone;
    }

    public String getWorkDays() {
        return workDays;
    }
}
