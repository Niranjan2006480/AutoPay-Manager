package com.autopaymanager.exception;

/**
 * Thrown when login credentials (email or password) are invalid.
 */
public class InvalidCredentialsException extends RuntimeException {

    /**
     * Constructs an InvalidCredentialsException with a safe error message.
     *
     * @param message generic invalid-credentials message (never exposes sensitive details)
     */
    public InvalidCredentialsException(String message) {
        super(message);
    }
}
