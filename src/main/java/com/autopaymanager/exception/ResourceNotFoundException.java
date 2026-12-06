package com.autopaymanager.exception;

/**
 * Thrown when a requested entity (User, Autopay, PaymentTransaction, or Reminder)
 * cannot be found in the database.
 * Extends IllegalArgumentException to preserve compatibility with existing service tests
 * while allowing GlobalExceptionHandler to return HTTP 404 Not Found.
 */
public class ResourceNotFoundException extends IllegalArgumentException {

    /**
     * Constructs a ResourceNotFoundException with a descriptive detail message.
     *
     * @param message explanation of which resource was not found
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
