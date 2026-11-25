package com.vsp.catalog.clock.adapter.out.persistence;

import com.vsp.catalog.shared.time.ClockMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Append-only history of clock changes; the latest row is the current state. */
@Entity
@Table(name = "system_clock_change")
public class SystemClockChangeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, updatable = false)
    private ClockMode mode;

    @Column(name = "fixed_instant", updatable = false)
    private Instant fixedInstant;

    @Column(name = "offset_value", updatable = false)
    private String offset;

    @Column(name = "changed_by", nullable = false, updatable = false)
    private String changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    @Column(name = "note", updatable = false)
    private String note;

    protected SystemClockChangeEntity() {}

    public SystemClockChangeEntity(
            ClockMode mode, Instant fixedInstant, String offset, String changedBy, Instant changedAt, String note) {
        this.mode = mode;
        this.fixedInstant = fixedInstant;
        this.offset = offset;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
        this.note = note;
    }

    public Long getId() {
        return id;
    }

    public ClockMode getMode() {
        return mode;
    }

    public Instant getFixedInstant() {
        return fixedInstant;
    }

    public String getOffset() {
        return offset;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public Instant getChangedAt() {
        return changedAt;
    }

    public String getNote() {
        return note;
    }
}
