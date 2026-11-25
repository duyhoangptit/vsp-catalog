package com.vsp.catalog.reference.adapter.out.persistence;

import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "country")
@SQLRestriction("is_deleted = false")
public class CountryEntity extends AuditableEntity {

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "alpha3", nullable = false)
    private String alpha3;

    @Column(name = "numeric_code")
    private String numericCode;

    @Column(name = "name_vi", nullable = false)
    private String nameVi;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "phone_code")
    private String phoneCode;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected CountryEntity() {}

    public CountryEntity(String code) {
        this.code = code;
    }

    public void update(
            String alpha3,
            String numericCode,
            String nameVi,
            String nameEn,
            String phoneCode,
            int sortOrder,
            boolean active) {
        this.alpha3 = alpha3;
        this.numericCode = numericCode;
        this.nameVi = nameVi;
        this.nameEn = nameEn;
        this.phoneCode = phoneCode;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    public String getCode() {
        return code;
    }

    public String getAlpha3() {
        return alpha3;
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

    public String getPhoneCode() {
        return phoneCode;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }
}
