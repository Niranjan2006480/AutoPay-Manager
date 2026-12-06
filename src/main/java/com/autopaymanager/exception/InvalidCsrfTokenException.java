package com.autopaymanager.exception;

/**
 * Thrown when a state-changing REST request under /api/** is missing a CSRF token
 * or supplies a token that does not match the server-side HttpSession CSRF token.
 */
public class InvalidCsrfTokenException extends RuntimeException {

    /**
     * Constructs an InvalidCsrfTokenException with a safe error message.
     *
     * @param message description of the CSRF validation failure without exposing token values
     */
    public InvalidCsrfTokenException(String message) {
        super(message);
    }
}
