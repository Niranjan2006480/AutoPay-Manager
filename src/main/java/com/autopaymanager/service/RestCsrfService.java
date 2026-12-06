package com.autopaymanager.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Service;

/**
 * Service managing session-bound CSRF tokens for REST API endpoints.
 * Uses SecureRandom with Base64 URL-safe encoding and constant-time token comparison.
 */
// @Service registers this CSRF token manager as a Spring-managed bean.
@Service
public class RestCsrfService {

    public static final String CSRF_HEADER_NAME = "X-CSRF-TOKEN";
    public static final String SESSION_CSRF_TOKEN_KEY = "CSRF_TOKEN";
    private static final int TOKEN_BYTE_LENGTH = 32;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a cryptographically secure random Base64 URL-safe CSRF token.
     *
     * @return newly generated CSRF token string
     */
    public String generateToken() {
        byte[] randomBytes = new byte[TOKEN_BYTE_LENGTH];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    /**
     * Retrieves the CSRF token bound to the current HttpSession, creating a session
     * and generating a new token if one does not yet exist.
     *
     * @param request the current HTTP request
     * @return the session-bound CSRF token
     */
    public String getOrCreateToken(HttpServletRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("HTTP request cannot be null");
        }
        HttpSession session = request.getSession(true);
        Object existing = session.getAttribute(SESSION_CSRF_TOKEN_KEY);
        if (existing instanceof String existingToken && !existingToken.isBlank()) {
            return existingToken;
        }
        String newToken = generateToken();
        session.setAttribute(SESSION_CSRF_TOKEN_KEY, newToken);
        return newToken;
    }

    /**
     * Generates and binds a fresh CSRF token to the given HttpSession, replacing any previous token.
     *
     * @param session the active HttpSession
     * @return the newly rotated CSRF token
     */
    public String rotateToken(HttpSession session) {
        if (session == null) {
            throw new IllegalArgumentException("HttpSession cannot be null");
        }
        String rotatedToken = generateToken();
        session.setAttribute(SESSION_CSRF_TOKEN_KEY, rotatedToken);
        return rotatedToken;
    }

    /**
     * Removes the CSRF token from the current HttpSession if a session exists.
     *
     * @param request the current HTTP request
     */
    public void invalidateToken(HttpServletRequest request) {
        if (request != null) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                try {
                    session.removeAttribute(SESSION_CSRF_TOKEN_KEY);
                } catch (IllegalStateException ignored) {
                    // Session already invalidated
                }
            }
        }
    }

    /**
     * Validates that the incoming request includes an X-CSRF-TOKEN header matching
     * the token stored in the server-side HttpSession using constant-time comparison.
     *
     * @param request the incoming HTTP request
     * @return true if a valid session exists with a stored token matching the request header
     */
    public boolean isValidToken(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        Object storedAttribute;
        try {
            long now = System.currentTimeMillis();
            int maxInactiveSeconds = session.getMaxInactiveInterval();
            Object lastActivityAttr = session.getAttribute(RestAuthSessionService.SESSION_LAST_ACTIVITY_KEY);
            long lastActivityMillis = (lastActivityAttr instanceof Long ts)
                    ? ts
                    : session.getLastAccessedTime();

            if (maxInactiveSeconds > 0 && (now - lastActivityMillis) > maxInactiveSeconds * 1000L) {
                session.invalidate();
                return false;
            }
            storedAttribute = session.getAttribute(SESSION_CSRF_TOKEN_KEY);
        } catch (IllegalStateException ex) {
            return false;
        }
        if (!(storedAttribute instanceof String storedToken) || storedToken.isBlank()) {
            return false;
        }
        String headerToken = request.getHeader(CSRF_HEADER_NAME);
        if (headerToken == null || headerToken.isBlank()) {
            return false;
        }
        byte[] expectedBytes = storedToken.getBytes(StandardCharsets.UTF_8);
        byte[] providedBytes = headerToken.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, providedBytes);
    }
}
