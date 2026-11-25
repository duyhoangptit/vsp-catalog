package com.vsp.catalog.reference.adapter.out.persistence;

import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "bank")
@SQLRestriction("is_deleted = false")
public class BankEntity extends AuditableEntity {

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "short_name", nullable = false)
    private String shortName;

    @Column(name = "name_vi", nullable = false)
    private String nameVi;

    @Column(name = "name_en")
    private String nameEn;

    @Column(name = "napas_bin")
    private String napasBin;

    @Column(name = "citad_code")
    private String citadCode;

    @Column(name = "swift_code")
    private String swiftCode;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "logo_object_key")
    private String logoObjectKey;

    protected BankEntity() {}

    public BankEntity(String code) {
        this.code = code;
    }

    public void update(
            String shortName,
            String nameVi,
            String nameEn,
            String napasBin,
            String citadCode,
            String swiftCode,
            int sortOrder,
            boolean active) {
        this.shortName = shortName;
        this.nameVi = nameVi;
        this.nameEn = nameEn;
        this.napasBin = napasBin;
        this.citadCode = citadCode;
        this.swiftCode = swiftCode;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    public String getCode() {
        return code;
    }

    public String getShortName() {
        return shortName;
    }

    public String getNameVi() {
        return nameVi;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getNapasBin() {
        return napasBin;
    }

    public String getCitadCode() {
        return citadCode;
    }

    public String getSwiftCode() {
        return swiftCode;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }

    public String getLogoObjectKey() {
        return logoObjectKey;
    }

    public void setLogoObjectKey(String logoObjectKey) {
        this.logoObjectKey = logoObjectKey;
    }
}
