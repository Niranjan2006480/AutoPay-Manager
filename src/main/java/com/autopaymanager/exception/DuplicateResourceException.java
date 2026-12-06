package com.autopaymanager.exception;

/**
 * Thrown when a duplicate unique resource (such as an already registered email) is submitted.
 * Extends IllegalArgumentException to preserve compatibility with existing registration tests
 * while allowing GlobalExceptionHandler to return HTTP 409 Conflict.
 */
public class DuplicateResourceException extends IllegalArgumentException {

    /**
     * Constructs a DuplicateResourceException with a descriptive conflict message.
     *
     * @param message explanation of the duplicate resource conflict
     */
    public DuplicateResourceException(String message) {
        super(message);
    }
}
