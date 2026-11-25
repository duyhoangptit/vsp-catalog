package com.vsp.catalog.importer.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "import_job")
public class ImportJobEntity {

    public static final String RUNNING = "RUNNING";
    public static final String SUCCEEDED = "SUCCEEDED";
    public static final String FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "target", nullable = false, updatable = false)
    private String target;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "file_name", nullable = false, updatable = false)
    private String fileName;

    @Column(name = "object_key", nullable = false, updatable = false)
    private String objectKey;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "applied_rows", nullable = false)
    private int appliedRows;

    @Column(name = "error_count", nullable = false)
    private int errorCount;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "errors", nullable = false)
    private String errors;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "created_by", nullable = false, updatable = false)
    private String createdBy;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected ImportJobEntity() {}

    public ImportJobEntity(String target, String fileName, String objectKey, Instant createdAt, String createdBy) {
        this.target = target;
        this.fileName = fileName;
        this.objectKey = objectKey;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.status = RUNNING;
        this.errors = "[]";
    }

    public void finish(String status, int totalRows, int appliedRows, int errorCount, String errorsJson, Instant at) {
        this.status = status;
        this.totalRows = totalRows;
        this.appliedRows = appliedRows;
        this.errorCount = errorCount;
        this.errors = errorsJson;
        this.finishedAt = at;
    }

    public Long getId() {
        return id;
    }

    public String getTarget() {
        return target;
    }

    public String getStatus() {
        return status;
    }

    public String getFileName() {
        return fileName;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public int getAppliedRows() {
        return appliedRows;
    }

    public int getErrorCount() {
        return errorCount;
    }

    public String getErrors() {
        return errors;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }
}
