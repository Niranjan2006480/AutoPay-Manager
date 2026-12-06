package com.autopaymanager.exception;

/**
 * Thrown when an authenticated user attempts to read or modify a resource
 * owned by another user.
 * Extends IllegalArgumentException to preserve compatibility with existing ownership tests
 * while allowing GlobalExceptionHandler to return HTTP 403 Forbidden.
 */
public class UnauthorizedAccessException extends IllegalArgumentException {

    /**
     * Constructs an UnauthorizedAccessException with an ownership error message.
     *
     * @param message explanation of the unauthorized access attempt
     */
    public UnauthorizedAccessException(String message) {
        super(message);
    }
}
