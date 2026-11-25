package com.vsp.catalog.shared.web;

import com.vsp.catalog.shared.domain.ErrorCode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Business error rendered as RFC 9457 Problem Details with a stable {@code code}. */
public class CatalogException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ErrorCode code;
    private final transient List<FieldError> fieldErrors;
    private final transient Map<String, Object> properties;

    public CatalogException(ErrorCode code, String detail, List<FieldError> fieldErrors, Map<String, Object> props) {
        super(detail == null ? code.title() : detail);
        this.code = code;
        this.fieldErrors = List.copyOf(fieldErrors);
        this.properties = new LinkedHashMap<>(props);
    }

    public CatalogException(ErrorCode code, String detail) {
        this(code, detail, List.of(), Map.of());
    }

    public static CatalogException notFound(String what, Object key) {
        return new CatalogException(ErrorCode.NOT_FOUND, what + " not found: " + key);
    }

    public static CatalogException field(String field, String message) {
        return new CatalogException(
                ErrorCode.INVALID_FIELD, message, List.of(new FieldError(field, message)), Map.of());
    }

    public static CatalogException duplicate(String what, Object key) {
        return new CatalogException(ErrorCode.DUPLICATE, what + " already exists: " + key);
    }

    public static CatalogException versionConflict(long currentVersion) {
        return new CatalogException(
                ErrorCode.VERSION_CONFLICT,
                ErrorCode.VERSION_CONFLICT.title(),
                List.of(),
                Map.of("current_version", currentVersion));
    }

    public ErrorCode code() {
        return code;
    }

    public int status() {
        return code.httpStatus();
    }

    public List<FieldError> fieldErrors() {
        return fieldErrors;
    }

    public Map<String, Object> properties() {
        return properties;
    }
}
