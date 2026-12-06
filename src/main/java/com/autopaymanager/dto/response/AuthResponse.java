package com.autopaymanager.dto.response;

/**
 * Response DTO returned after successful user registration or login.
 */
public class AuthResponse {

    private String message;
    private UserResponse user;
    private String csrfToken;

    public AuthResponse() {
    }

    public AuthResponse(String message, UserResponse user) {
        this.message = message;
        this.user = user;
    }

    public AuthResponse(String message, UserResponse user, String csrfToken) {
        this.message = message;
        this.user = user;
        this.csrfToken = csrfToken;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public UserResponse getUser() {
        return user;
    }

    public void setUser(UserResponse user) {
        this.user = user;
    }

    public String getCsrfToken() {
        return csrfToken;
    }

    public void setCsrfToken(String csrfToken) {
        this.csrfToken = csrfToken;
    }
}
