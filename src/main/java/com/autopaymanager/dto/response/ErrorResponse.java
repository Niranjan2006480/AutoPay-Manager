package com.autopaymanager.dto.response;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Standard JSON error response returned by GlobalExceptionHandler for REST API failures.
 */
public class ErrorResponse {

    private LocalDateTime timestamp;
    private int status;
    private String error;
    private String message;
    private String path;
    private Map<String, String> validationErrors;

    /**
     * Default no-argument constructor required by Jackson JSON serialization.
     */
    public ErrorResponse() {
    }

    /**
     * Constructs an ErrorResponse without field-level validation details.
     *
     * @param status  HTTP status code
     * @param error   short HTTP status reason
     * @param message human-readable error description
     * @param path    request URI path
     */
    public ErrorResponse(int status, String error, String message, String path) {
        this.timestamp = LocalDateTime.now();
        this.status = status;
        this.error = error;
        this.message = message;
        this.path = path;
    }

    /**
     * Constructs an ErrorResponse including field-level Jakarta validation errors.
     *
     * @param status           HTTP status code
     * @param error            short HTTP status reason
     * @param message          summary error message
     * @param path             request URI path
     * @param validationErrors map of field names to validation error messages
     */
    public ErrorResponse(int status, String error, String message, String path,
                         Map<String, String> validationErrors) {
        this(status, error, message, path);
        this.validationErrors = validationErrors;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public Map<String, String> getValidationErrors() {
        return validationErrors;
    }

    public void setValidationErrors(Map<String, String> validationErrors) {
        this.validationErrors = validationErrors;
    }
}
