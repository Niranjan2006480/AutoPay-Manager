package com.autopaymanager.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Service;

/**
 * Manages cryptographically secure, session-bound, user-bound, single-use OAuth state values
 * for the Gmail Authorization Code flow.
 */
@Service
public class GmailOAuthStateService {

    public static final String SESSION_STATE_KEY = "GMAIL_OAUTH_STATE";
    public static final String SESSION_STATE_USER_ID_KEY = "GMAIL_OAUTH_STATE_USER_ID";
    public static final String SESSION_STATE_EXPIRES_KEY = "GMAIL_OAUTH_STATE_EXPIRES_MS";
    private static final long STATE_TTL_MS = 10L * 60L * 1000L; // 10 minutes
    private static final int STATE_BYTES = 32;

    private final SecureRandom secureRandom = new SecureRandom();

    public String createState(HttpServletRequest request, Long userId) {
        if (request == null || userId == null) {
            throw new IllegalArgumentException("HTTP request and authenticated user ID are required");
        }
        byte[] bytes = new byte[STATE_BYTES];
        secureRandom.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        HttpSession session = request.getSession(true);
        session.setAttribute(SESSION_STATE_KEY, state);
        session.setAttribute(SESSION_STATE_USER_ID_KEY, userId);
        session.setAttribute(SESSION_STATE_EXPIRES_KEY, System.currentTimeMillis() + STATE_TTL_MS);
        return state;
    }

    /**
     * Validates and immediately consumes the OAuth state bound to the user's session.
     * Uses constant-time comparison to prevent timing side-channels.
     */
    public boolean validateAndConsume(HttpServletRequest request, Long userId, String providedState) {
        if (request == null || userId == null || providedState == null || providedState.isBlank()) {
            return false;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        try {
            Object storedStateObj = session.getAttribute(SESSION_STATE_KEY);
            Object storedUserObj = session.getAttribute(SESSION_STATE_USER_ID_KEY);
            Object expiresObj = session.getAttribute(SESSION_STATE_EXPIRES_KEY);

            // Always consume immediately (one-time use)
            session.removeAttribute(SESSION_STATE_KEY);
            session.removeAttribute(SESSION_STATE_USER_ID_KEY);
            session.removeAttribute(SESSION_STATE_EXPIRES_KEY);

            if (!(storedStateObj instanceof String storedState)
                    || !(storedUserObj instanceof Long storedUserId)
                    || !(expiresObj instanceof Long expiresAt)) {
                return false;
            }
            if (!storedUserId.equals(userId)) {
                return false;
            }
            if (System.currentTimeMillis() > expiresAt) {
                return false;
            }
            return MessageDigest.isEqual(
                    storedState.getBytes(StandardCharsets.UTF_8),
                    providedState.getBytes(StandardCharsets.UTF_8)
            );
        } catch (IllegalStateException ex) {
            return false;
        }
    }
}
