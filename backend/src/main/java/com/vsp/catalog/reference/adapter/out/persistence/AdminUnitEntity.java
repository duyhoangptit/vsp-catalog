package com.vsp.catalog.reference.adapter.out.persistence;

import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "admin_unit")
@SQLRestriction("is_deleted = false")
public class AdminUnitEntity extends AuditableEntity {

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "level", nullable = false, updatable = false)
    private String level;

    @Column(name = "unit_type", nullable = false)
    private String unitType;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "name_vi", nullable = false)
    private String nameVi;

    @Column(name = "name_en")
    private String nameEn;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected AdminUnitEntity() {}

    public AdminUnitEntity(String code, String level) {
        this.code = code;
        this.level = level;
    }

    public void update(
            String unitType,
            Long parentId,
            String nameVi,
            String nameEn,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            int sortOrder,
            boolean active) {
        this.unitType = unitType;
        this.parentId = parentId;
        this.nameVi = nameVi;
        this.nameEn = nameEn;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    public String getCode() {
        return code;
    }

    public String getLevel() {
        return level;
    }

    public String getUnitType() {
        return unitType;
    }

    public Long getParentId() {
        return parentId;
    }

    public String getNameVi() {
        return nameVi;
    }

    public String getNameEn() {
        return nameEn;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }
}
