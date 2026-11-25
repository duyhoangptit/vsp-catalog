package com.vsp.catalog.lookup.adapter.out.persistence;

import com.vsp.catalog.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "lookup_type")
@SQLRestriction("is_deleted = false")
public class LookupTypeEntity extends AuditableEntity {

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "is_system", nullable = false)
    private boolean system;

    @Column(name = "is_hierarchical", nullable = false)
    private boolean hierarchical;

    protected LookupTypeEntity() {}

    public LookupTypeEntity(String code, String name, String description, boolean system, boolean hierarchical) {
        this.code = code;
        update(name, description, system, hierarchical);
    }

    public final void update(String name, String description, boolean system, boolean hierarchical) {
        this.name = name;
        this.description = description;
        this.system = system;
        this.hierarchical = hierarchical;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isSystem() {
        return system;
    }

    public boolean isHierarchical() {
        return hierarchical;
    }
}
