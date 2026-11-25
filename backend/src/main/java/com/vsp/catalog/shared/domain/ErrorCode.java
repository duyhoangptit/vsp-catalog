package com.vsp.catalog.shared.domain;

/** Stable error codes rendered as {@code code} in RFC 9457 problem documents. */
public enum ErrorCode {
    UNAUTHORIZED(401, "Authentication required"),
    FORBIDDEN(403, "Operation not allowed"),
    NOT_FOUND(404, "Not found"),
    VALIDATION_ERROR(422, "Validation failed"),
    INVALID_FIELD(422, "Invalid field"),
    RESERVED_CODE(422, "Code is reserved"),
    VERSION_CONFLICT(409, "The record was modified by someone else"),
    DUPLICATE(409, "A record with the same key already exists"),
    CONSTRAINT_VIOLATION(409, "The change violates a data constraint"),
    SYSTEM_RECORD(409, "System records cannot be deleted or re-keyed"),
    IN_USE(409, "The record is still referenced"),
    IMPORT_FAILED(422, "Import file is invalid"),
    STORAGE_UNAVAILABLE(503, "Object storage unavailable"),
    INTERNAL_ERROR(500, "Internal error");

    private final int httpStatus;
    private final String title;

    ErrorCode(int httpStatus, String title) {
        this.httpStatus = httpStatus;
        this.title = title;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String title() {
        return title;
    }
}
