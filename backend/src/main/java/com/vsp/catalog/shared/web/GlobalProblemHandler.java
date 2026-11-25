package com.vsp.catalog.shared.web;

import com.vsp.catalog.shared.domain.ErrorCode;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** RFC 9457 error rendering for every REST endpoint. */
@RestControllerAdvice
public class GlobalProblemHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalProblemHandler.class);

    @ExceptionHandler(CatalogException.class)
    public ResponseEntity<Map<String, Object>> handleCatalog(CatalogException e) {
        log.warn("Request rejected {} [{}]: {}", e.status(), e.code(), e.getMessage());
        return respond(e.status(), ProblemFactory.from(e));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleInvalid(MethodArgumentNotValidException e) {
        List<FieldError> errors = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldError(snake(fe.getField()), fe.getDefaultMessage()))
                .toList();
        return validation(errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, Object>> handleMethodValidation(HandlerMethodValidationException e) {
        List<FieldError> errors = e.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(err -> new FieldError(r.getMethodParameter().getParameterName(), err.getDefaultMessage())))
                .toList();
        return validation(errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, Object>> handleConstraint(ConstraintViolationException e) {
        List<FieldError> errors = e.getConstraintViolations().stream()
                .map(v -> new FieldError(snake(lastNode(v.getPropertyPath().toString())), v.getMessage()))
                .toList();
        return validation(errors);
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MissingServletRequestParameterException.class,
        MissingServletRequestPartException.class,
        MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<Map<String, Object>> handleBadRequest(Exception e) {
        String detail = e instanceof MissingServletRequestParameterException p
                ? "Missing parameter " + p.getParameterName()
                : e instanceof MissingServletRequestPartException p
                        ? "Missing part " + p.getRequestPartName()
                        : e instanceof MethodArgumentTypeMismatchException t
                                ? "Invalid value for " + t.getName()
                                : "Malformed request body";
        log.warn("Bad request: {}", e.getMessage());
        return respond(400, ProblemFactory.problem(ErrorCode.VALIDATION_ERROR, 400, detail));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleTooLarge(MaxUploadSizeExceededException e) {
        return respond(413, ProblemFactory.problem(ErrorCode.VALIDATION_ERROR, 413, "File too large"));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleOptimisticLock(ObjectOptimisticLockingFailureException e) {
        return respond(
                409, ProblemFactory.problem(ErrorCode.VERSION_CONFLICT, 409, ErrorCode.VERSION_CONFLICT.title()));
    }

    /** Unique / check / foreign-key violations that slipped past service pre-checks (e.g. concurrent writes). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleIntegrity(DataIntegrityViolationException e) {
        String constraint = constraintName(e);
        ErrorCode code = constraint.startsWith("uq_")
                ? ErrorCode.DUPLICATE
                : constraint.endsWith("_fkey") ? ErrorCode.IN_USE : ErrorCode.CONSTRAINT_VIOLATION;
        log.warn("Constraint violation {} -> {}", constraint, code);
        Map<String, Object> body = ProblemFactory.problem(code, 409, code.title());
        if (!constraint.isEmpty()) {
            body.put("constraint", constraint);
        }
        return respond(409, body);
    }

    @ExceptionHandler({AccessDeniedException.class, AuthorizationDeniedException.class})
    public ResponseEntity<Map<String, Object>> handleDenied(Exception e) {
        return respond(403, ProblemFactory.problem(ErrorCode.FORBIDDEN, 403, ErrorCode.FORBIDDEN.title()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNoResource(NoResourceFoundException e) {
        return respond(404, ProblemFactory.problem(ErrorCode.NOT_FOUND, 404, "Not found"));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleMethod(HttpRequestMethodNotSupportedException e) {
        return respond(405, ProblemFactory.problem(ErrorCode.VALIDATION_ERROR, 405, "Method not allowed"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleMediaType(HttpMediaTypeNotSupportedException e) {
        return respond(415, ProblemFactory.problem(ErrorCode.VALIDATION_ERROR, 415, "Unsupported media type"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception e) {
        log.error("Unexpected error [{}]", e.getClass().getSimpleName(), e);
        return respond(500, ProblemFactory.problem(ErrorCode.INTERNAL_ERROR, 500, "An unexpected error occurred"));
    }

    private static ResponseEntity<Map<String, Object>> validation(List<FieldError> errors) {
        Map<String, Object> body = ProblemFactory.problem(ErrorCode.VALIDATION_ERROR, 422, "Request validation failed");
        body.put("errors", errors);
        return respond(422, body);
    }

    private static ResponseEntity<Map<String, Object>> respond(int status, Map<String, Object> body) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
    }

    static String constraintName(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof org.hibernate.exception.ConstraintViolationException cve
                    && cve.getConstraintName() != null) {
                return cve.getConstraintName().toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }

    private static String lastNode(String path) {
        int dot = path.lastIndexOf('.');
        return dot < 0 ? path : path.substring(dot + 1);
    }

    static String snake(String camel) {
        return camel.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }
}
