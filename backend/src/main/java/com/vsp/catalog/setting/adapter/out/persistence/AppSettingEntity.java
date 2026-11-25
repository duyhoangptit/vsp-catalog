package com.vsp.catalog.setting.adapter.out.persistence;

import com.vsp.catalog.setting.domain.ValueType;
import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "app_setting")
@SQLRestriction("is_deleted = false")
public class AppSettingEntity extends AuditableEntity {

    @Column(name = "setting_key", nullable = false, updatable = false)
    private String key;

    @Column(name = "setting_value", nullable = false)
    private String value;

    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", nullable = false)
    private ValueType valueType;

    @Column(name = "description")
    private String description;

    @Column(name = "is_public", nullable = false)
    private boolean publicSetting;

    protected AppSettingEntity() {}

    public AppSettingEntity(String key) {
        this.key = key;
    }

    public void update(String value, ValueType valueType, String description, boolean publicSetting) {
        this.value = value;
        this.valueType = valueType;
        this.description = description;
        this.publicSetting = publicSetting;
    }

    public String getKey() {
        return key;
    }

    public String getValue() {
        return value;
    }

    public ValueType getValueType() {
        return valueType;
    }

    public String getDescription() {
        return description;
    }

    public boolean isPublicSetting() {
        return publicSetting;
    }
}
