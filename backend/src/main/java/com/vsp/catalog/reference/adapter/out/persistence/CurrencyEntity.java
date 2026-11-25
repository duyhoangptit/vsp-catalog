package com.vsp.catalog.reference.adapter.out.persistence;

import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "currency")
@SQLRestriction("is_deleted = false")
public class CurrencyEntity extends AuditableEntity {

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "numeric_code")
    private String numericCode;

    @Column(name = "name_vi", nullable = false)
    private String nameVi;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "symbol")
    private String symbol;

    @Column(name = "minor_unit", nullable = false)
    private short minorUnit;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected CurrencyEntity() {}

    public CurrencyEntity(String code) {
        this.code = code;
    }

    public void update(
            String numericCode,
            String nameVi,
            String nameEn,
            String symbol,
            short minorUnit,
            int sortOrder,
            boolean active) {
        this.numericCode = numericCode;
        this.nameVi = nameVi;
        this.nameEn = nameEn;
        this.symbol = symbol;
        this.minorUnit = minorUnit;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    public String getCode() {
        return code;
    }

    public String getNumericCode() {
        return numericCode;
    }

    public String getNameVi() {
        return nameVi;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getSymbol() {
        return symbol;
    }

    public short getMinorUnit() {
        return minorUnit;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }
}
