package com.vsp.catalog.lookup.adapter.out.persistence;

import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "lookup_value")
@SQLRestriction("is_deleted = false")
public class LookupValueEntity extends AuditableEntity {

    @Column(name = "type_id", nullable = false, updatable = false)
    private Long typeId;

    /** Business key; immutable because children (possibly of other types) reference it. */
    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "label_vi", nullable = false)
    private String labelVi;

    @Column(name = "label_en")
    private String labelEn;

    @Column(name = "description")
    private String description;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    /** JSON object text (validated by the service). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attributes", nullable = false)
    private String attributes;

    protected LookupValueEntity() {}

    public LookupValueEntity(Long typeId, String code) {
        this.typeId = typeId;
        this.code = code;
        this.active = true;
        this.attributes = "{}";
    }

    public void update(
            String labelVi,
            String labelEn,
            String description,
            Long parentId,
            int sortOrder,
            boolean active,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String attributes) {
        this.labelVi = labelVi;
        this.labelEn = labelEn;
        this.description = description;
        this.parentId = parentId;
        this.sortOrder = sortOrder;
        this.active = active;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.attributes = attributes == null ? "{}" : attributes;
    }

    public Long getTypeId() {
        return typeId;
    }

    public String getCode() {
        return code;
    }

    public String getLabelVi() {
        return labelVi;
    }

    public String getLabelEn() {
        return labelEn;
    }

    public String getDescription() {
        return description;
    }

    public Long getParentId() {
        return parentId;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public String getAttributes() {
        return attributes;
    }
}
