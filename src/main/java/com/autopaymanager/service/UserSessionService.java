package com.autopaymanager.service;

import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.VaadinSessionState;
import com.vaadin.flow.server.WrappedSession;
import org.springframework.stereotype.Service;

/**
 * Service managing user session state using VaadinSession.
 * Rotates the underlying servlet HttpSession on Vaadin authentication to prevent
 * session fixation and invalidates bound servlet/REST session state cleanly on logout.
 */
@Service
public class UserSessionService {

    public static final String USER_ID_SESSION_KEY = "LOGGED_IN_USER_ID";

    /**
     * Stores the logged-in user ID into the current VaadinSession after clearing
     * pre-login REST/CSRF attributes and rotating the underlying servlet session ID
     * to prevent session fixation while preserving Vaadin UI navigation.
     */
    public void setLoggedInUser(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null || isClosingOrClosed(session)) {
            return;
        }

        VaadinRequest request = VaadinService.getCurrentRequest();
        WrappedSession oldWrappedSession = resolveRequestWrappedSession(request);
        if (oldWrappedSession == null) {
            oldWrappedSession = session.getSession();
        }

        if (oldWrappedSession != null) {
            clearRestSessionAttributes(oldWrappedSession);
        }

        if (request != null && resolveRequestWrappedSession(request) != null) {
            try {
                VaadinService.reinitializeSession(request);
            } catch (IllegalStateException ex) {
                // Pre-login servlet session was already invalidated concurrently
            }
            WrappedSession rotatedSession = resolveRequestWrappedSession(request);
            if (rotatedSession != null) {
                clearRestSessionAttributes(rotatedSession);
                rotatedSession.setMaxInactiveInterval(RestAuthSessionService.SESSION_TIMEOUT_SECONDS);
            }
        } else if (oldWrappedSession != null) {
            try {
                oldWrappedSession.setMaxInactiveInterval(RestAuthSessionService.SESSION_TIMEOUT_SECONDS);
            } catch (IllegalStateException ignored) {
                // Underlying HttpSession already invalidated
            }
        }

        session.setAttribute(USER_ID_SESSION_KEY, userId);
    }

    /**
     * Retrieves the logged-in user ID from the current VaadinSession.
     */
    public Long getLoggedInUserId() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null && !isClosingOrClosed(session)) {
            Object userId = session.getAttribute(USER_ID_SESSION_KEY);
            if (userId instanceof Long) {
                return (Long) userId;
            }
        }
        return null;
    }

    /**
     * Returns true if a user is currently logged into the session.
     */
    public boolean isLoggedIn() {
        return getLoggedInUserId() != null;
    }

    /**
     * Clears the Vaadin user ID and any REST/CSRF attributes, safely invalidates only
     * the underlying servlet HttpSession bound to this VaadinSession, and closes the VaadinSession.
     * Safe to invoke repeatedly.
     */
    public void logout() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null || isClosingOrClosed(session)) {
            return;
        }

        session.setAttribute(USER_ID_SESSION_KEY, null);

        WrappedSession boundSession = session.getSession();
        if (boundSession == null) {
            WrappedSession requestSession = resolveRequestWrappedSession(VaadinService.getCurrentRequest());
            if (requestSession != null && isOwnedByVaadinSession(requestSession, session)) {
                boundSession = requestSession;
            }
        }

        if (boundSession != null) {
            clearRestSessionAttributes(boundSession);
            try {
                boundSession.invalidate();
            } catch (IllegalStateException ignored) {
                // Underlying HttpSession was already invalidated
            }
        }

        session.close();
    }

    private static boolean isClosingOrClosed(VaadinSession session) {
        VaadinSessionState state = session.getState();
        return state == VaadinSessionState.CLOSING || state == VaadinSessionState.CLOSED;
    }

    private static WrappedSession resolveRequestWrappedSession(VaadinRequest request) {
        if (request == null) {
            return null;
        }
        try {
            return request.getWrappedSession(false);
        } catch (IllegalStateException ex) {
            return null;
        }
    }

    private static void clearRestSessionAttributes(WrappedSession wrappedSession) {
        try {
            wrappedSession.removeAttribute(RestAuthSessionService.SESSION_USER_ID_KEY);
            wrappedSession.removeAttribute(RestAuthSessionService.SESSION_LAST_ACTIVITY_KEY);
            wrappedSession.removeAttribute(RestCsrfService.SESSION_CSRF_TOKEN_KEY);
        } catch (IllegalStateException ignored) {
            // Underlying HttpSession was already invalidated
        }
    }

    private static boolean isOwnedByVaadinSession(WrappedSession wrappedSession, VaadinSession targetSession) {
        try {
            for (String attrName : wrappedSession.getAttributeNames()) {
                if (wrappedSession.getAttribute(attrName) == targetSession) {
                    return true;
                }
            }
        } catch (IllegalStateException ignored) {
            // Underlying HttpSession was already invalidated
        }
        return false;
    }
}
