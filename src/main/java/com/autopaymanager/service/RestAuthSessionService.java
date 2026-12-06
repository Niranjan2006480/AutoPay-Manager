package com.autopaymanager.service;

import com.autopaymanager.exception.AuthenticationRequiredException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

/**
 * Manages authenticated user identity in server-side HttpSession for REST API endpoints.
 * Ensures controllers resolve userId from the verified HttpSession and never trust a
 * client-supplied userId in query parameters or request JSON bodies.
 */
// @Service registers this session helper as a Spring-managed bean.
@Service
public class RestAuthSessionService {

    public static final String SESSION_USER_ID_KEY = "LOGGED_IN_USER_ID";
    public static final String SESSION_LAST_ACTIVITY_KEY = "SESSION_LAST_ACTIVITY_MILLIS";
    public static final int SESSION_TIMEOUT_SECONDS = 1800;

    private final RestCsrfService restCsrfService;

    /**
     * Constructor injection providing RestCsrfService for session-bound CSRF token rotation and invalidation.
     */
    public RestAuthSessionService(RestCsrfService restCsrfService) {
        this.restCsrfService = restCsrfService;
    }

    /**
     * Establishes a fresh server-side HttpSession for an authenticated user and rotates the CSRF token.
     * Any previous session is invalidated first to prevent session fixation attacks.
     *
     * @param request the current HTTP request
     * @param userId  the verified user ID from the database
     * @return the newly rotated CSRF token bound to the authenticated session
     */
    public String loginUser(HttpServletRequest request, Long userId) {
        if (request == null || userId == null) {
            throw new IllegalArgumentException("HTTP request and user ID are required");
        }
        HttpSession existingSession = request.getSession(false);
        if (existingSession != null) {
            existingSession.invalidate();
        }
        HttpSession newSession = request.getSession(true);
        newSession.setMaxInactiveInterval(SESSION_TIMEOUT_SECONDS);
        newSession.setAttribute(SESSION_USER_ID_KEY, userId);
        newSession.setAttribute(SESSION_LAST_ACTIVITY_KEY, System.currentTimeMillis());
        return restCsrfService.rotateToken(newSession);
    }

    /**
     * Resolves the currently authenticated user's ID from the server-side HttpSession.
     * Rejects missing, invalidated, or expired sessions with AuthenticationRequiredException (HTTP 401).
     *
     * @param request the current HTTP request
     * @return the authenticated user's ID
     */
    public Long getRequiredAuthenticatedUserId(HttpServletRequest request) {
        if (request == null) {
            throw new AuthenticationRequiredException("Authentication required. Please log in first.");
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            try {
                long now = System.currentTimeMillis();
                int maxInactiveSeconds = session.getMaxInactiveInterval();
                Object lastActivityAttr = session.getAttribute(SESSION_LAST_ACTIVITY_KEY);
                long lastActivityMillis = (lastActivityAttr instanceof Long ts)
                        ? ts
                        : session.getLastAccessedTime();

                if (maxInactiveSeconds > 0 && (now - lastActivityMillis) > maxInactiveSeconds * 1000L) {
                    session.invalidate();
                    throw new AuthenticationRequiredException("Session expired. Please log in again.");
                }

                Object attribute = session.getAttribute(SESSION_USER_ID_KEY);
                if (attribute instanceof Long userId) {
                    session.setAttribute(SESSION_LAST_ACTIVITY_KEY, now);
                    return userId;
                }
            } catch (IllegalStateException ex) {
                // Session was already invalidated or expired concurrently
                throw new AuthenticationRequiredException("Session expired or invalid. Please log in again.");
            }
        }
        throw new AuthenticationRequiredException("Authentication required. Please log in first.");
    }

    /**
     * Invalidates the session-bound CSRF token and the current HttpSession if one exists.
     * Safe to invoke repeatedly when no active session exists.
     *
     * @param request the current HTTP request
     */
    public void logout(HttpServletRequest request) {
        if (request != null) {
            restCsrfService.invalidateToken(request);
            HttpSession session = request.getSession(false);
            if (session != null) {
                try {
                    session.invalidate();
                } catch (IllegalStateException ignored) {
                    // Session was already invalidated; repeated logout remains safe
                }
            }
        }
    }
}
