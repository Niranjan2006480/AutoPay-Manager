package com.autopaymanager.exception;

/**
 * Thrown when a protected REST endpoint is called without an active authenticated session.
 */
public class AuthenticationRequiredException extends RuntimeException {

    /**
     * Constructs an AuthenticationRequiredException with an authentication prompt message.
     *
     * @param message explanation that authentication is required
     */
    public AuthenticationRequiredException(String message) {
        super(message);
    }
}
