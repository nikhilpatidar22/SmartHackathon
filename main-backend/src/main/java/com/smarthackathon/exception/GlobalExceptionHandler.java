package com.smarthackathon.exception;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.ErrorDetail;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Centralised exception handling so every error uses the documented envelope
 * and no stack trace or SQL detail leaks to clients.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException exception) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage(), "RESOURCE_NOT_FOUND", null);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(BadRequestException exception) {
        return build(
                HttpStatus.BAD_REQUEST,
                "Request validation failed",
                "VALIDATION_ERROR",
                exception.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiResponse<Void>> handleConflict(ConflictException exception) {
        return build(HttpStatus.CONFLICT, exception.getMessage(), "CONFLICT", null);
    }

    @ExceptionHandler(StorageUnavailableException.class)
    public ResponseEntity<ApiResponse<Void>> handleStorageUnavailable(StorageUnavailableException exception) {
        return build(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getMessage(),
                "STORAGE_UNAVAILABLE",
                exception.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleUploadTooLarge(MaxUploadSizeExceededException exception) {
        return build(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "Uploaded file is too large",
                "FILE_TOO_LARGE",
                "The maximum upload size is 20MB");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException exception) {
        List<ErrorDetail> details = exception.getBindingResult().getFieldErrors().stream()
                .map(this::toErrorDetail)
                .toList();

        return ResponseEntity.badRequest().body(
                ApiResponse.error("Request validation failed", details));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException exception) {
        List<ErrorDetail> details = exception.getConstraintViolations().stream()
                .map(violation -> new ErrorDetail(
                        "VALIDATION_ERROR",
                        violation.getPropertyPath().toString(),
                        violation.getMessage()))
                .toList();

        return ResponseEntity.badRequest().body(
                ApiResponse.error("Request validation failed", details));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadableBody(HttpMessageNotReadableException exception) {
        // An invalid enum or timestamp value is a client error with a precise
        // field, not a malformed body. Reporting the field helps API consumers.
        if (exception.getCause() instanceof InvalidFormatException invalidFormat) {
            String field = invalidFormat.getPath().stream()
                    .map(JsonMappingException.Reference::getFieldName)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining("."));
            String detail = field.isEmpty()
                    ? "A request field has an invalid value"
                    : "'" + field + "' has an invalid value";
            return build(HttpStatus.BAD_REQUEST, "Request validation failed", "VALIDATION_ERROR", detail);
        }

        return build(
                HttpStatus.BAD_REQUEST,
                "Malformed or missing JSON request body",
                "INVALID_JSON",
                "The request body must be valid JSON matching the API contract");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        String field = exception.getName();
        String message = "Parameter '%s' has an invalid value".formatted(field);
        return build(HttpStatus.BAD_REQUEST, message, "INVALID_PARAMETER", message);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException exception) {
        return build(
                HttpStatus.BAD_REQUEST,
                "A required query parameter is missing",
                "MISSING_PARAMETER",
                exception.getParameterName() + " is required");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException exception) {
        return build(HttpStatus.NOT_FOUND, "The requested endpoint does not exist", "ROUTE_NOT_FOUND", null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException exception) {
        return build(
                HttpStatus.FORBIDDEN,
                "Access denied",
                "FORBIDDEN",
                "You do not have permission to perform this action");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthentication(AuthenticationException exception) {
        return build(
                HttpStatus.UNAUTHORIZED,
                "Authentication failed",
                "UNAUTHORIZED",
                "A valid bearer access token is required");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrity(DataIntegrityViolationException exception) {
        log.warn("Data integrity violation", exception);
        return build(
                HttpStatus.CONFLICT,
                "The request conflicts with existing data",
                "DATA_INTEGRITY_VIOLATION",
                "A uniqueness or foreign-key constraint was violated");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception exception) {
        log.error("Unhandled exception", exception);
        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal server error",
                "INTERNAL_ERROR",
                "An unexpected error occurred");
    }

    private ErrorDetail toErrorDetail(FieldError fieldError) {
        return new ErrorDetail("VALIDATION_ERROR", fieldError.getField(), fieldError.getDefaultMessage());
    }

    private ResponseEntity<ApiResponse<Void>> build(
            HttpStatus status, String message, String code, String detail) {
        List<ErrorDetail> errors = detail == null
                ? List.of(new ErrorDetail(code, null, message))
                : List.of(new ErrorDetail(code, null, detail));
        return ResponseEntity.status(status).body(ApiResponse.error(message, errors));
    }
}
