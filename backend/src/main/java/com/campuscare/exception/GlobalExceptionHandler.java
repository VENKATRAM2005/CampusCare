package com.campuscare.exception;

import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(BadRequestException ex) {
        return buildError(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), "BAD_REQUEST");
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(ResourceNotFoundException ex) {
        return buildError(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "NOT_FOUND");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableMessage(HttpMessageNotReadableException ex) {
        Throwable cursor = ex.getCause();
        while (cursor != null) {
            if (cursor instanceof UnrecognizedPropertyException unrecognized) {
                return buildError(
                        HttpStatus.BAD_REQUEST,
                        "Bad Request",
                        "Unrecognized or disallowed field: " + unrecognized.getPropertyName(),
                        "UNRECOGNIZED_FIELD");
            }
            if (cursor instanceof BadRequestException badRequest) {
                return buildError(
                        HttpStatus.BAD_REQUEST,
                        "Bad Request",
                        badRequest.getMessage(),
                        "UNRECOGNIZED_FIELD");
            }
            cursor = cursor.getCause();
        }
        return buildError(
                HttpStatus.BAD_REQUEST,
                "Bad Request",
                "Invalid request payload or unsupported enum value",
                "INVALID_PAYLOAD");
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<Map<String, Object>> handleUnauthorized(UnauthorizedException ex) {
        return buildError(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), "UNAUTHORIZED");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> handleAuthenticationException(AuthenticationException ex) {
        if (ex instanceof DisabledException) {
            return buildError(
                    HttpStatus.UNAUTHORIZED,
                    "Unauthorized",
                    "Account is disabled",
                    "ACCOUNT_DISABLED");
        }
        return buildError(
                HttpStatus.UNAUTHORIZED,
                "Unauthorized",
                "Invalid loginId or password",
                "INVALID_CREDENTIALS");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(AccessDeniedException ex) {
        return buildError(
                HttpStatus.FORBIDDEN,
                "Forbidden",
                ex.getMessage() != null ? ex.getMessage() : "Access denied",
                "ACCESS_DENIED");
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(ConflictException ex) {
        return buildError(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "CONFLICT");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrity(DataIntegrityViolationException ex) {
        return buildError(
                HttpStatus.CONFLICT,
                "Conflict",
                "Resource already exists with conflicting unique field",
                "CONFLICT");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationErrorResponse> handleValidation(
            MethodArgumentNotValidException ex) {

        Map<String, String> errors = new LinkedHashMap<>();

        ex.getBindingResult().getFieldErrors()
                .forEach(error ->
                        errors.put(error.getField(), error.getDefaultMessage()));

        return ResponseEntity.badRequest().body(
                new ValidationErrorResponse(
                        LocalDateTime.now(),
                        400,
                        "Validation Failed",
                        errors
                )
        );
    }

    private ResponseEntity<Map<String, Object>> buildError(
            HttpStatus status,
            String error,
            String message,
            String code) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", status.value());
        body.put("error", error);
        body.put("message", message);
        body.put("code", code);
        return ResponseEntity.status(status).body(body);
    }
}
