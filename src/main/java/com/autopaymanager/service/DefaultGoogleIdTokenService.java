package com.autopaymanager.service;

import com.autopaymanager.config.GoogleIntegrationProperties;
import com.autopaymanager.exception.InvalidCredentialsException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Default implementation using Google's official GoogleIdTokenVerifier.
 * Validates RS256 signature against Google JWKS, audience, issuer, and token expiry.
 */
@Service
public class DefaultGoogleIdTokenService implements GoogleIdTokenService {

    private static final List<String> VALID_ISSUERS = List.of(
            "https://accounts.google.com",
            "accounts.google.com"
    );

    private final GoogleIntegrationProperties properties;

    public DefaultGoogleIdTokenService(GoogleIntegrationProperties properties) {
        this.properties = properties;
    }

    @Override
    public VerifiedGoogleIdentity verifyIdToken(String idTokenString) {
        if (!properties.isGoogleSignInConfigured()) {
            throw new IllegalStateException("Google Sign-In is not configured on this server (missing GOOGLE_SIGNIN_CLIENT_ID)");
        }
        if (idTokenString == null || idTokenString.isBlank()) {
            throw new InvalidCredentialsException("Google ID token is required");
        }

        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(),
                GsonFactory.getDefaultInstance()
        )
                .setAudience(Collections.singletonList(properties.getSignInClientId()))
                .setIssuers(VALID_ISSUERS)
                .build();

        GoogleIdToken idToken;
        try {
            idToken = verifier.verify(idTokenString.trim());
        } catch (Exception ex) {
            throw new InvalidCredentialsException("Unable to verify Google ID token");
        }

        if (idToken == null) {
            throw new InvalidCredentialsException("Invalid, expired, or mis-targeted Google ID token");
        }

        GoogleIdToken.Payload payload = idToken.getPayload();
        String subject = payload.getSubject();
        if (subject == null || subject.isBlank()) {
            throw new InvalidCredentialsException("Google ID token is missing required subject identifier");
        }

        // Extra defense-in-depth issuer check
        if (payload.getIssuer() == null || !VALID_ISSUERS.contains(payload.getIssuer())) {
            throw new InvalidCredentialsException("Invalid Google ID token issuer");
        }

        String email = payload.getEmail() != null ? payload.getEmail().trim().toLowerCase() : null;
        boolean emailVerified = Boolean.TRUE.equals(payload.getEmailVerified());
        Object nameClaim = payload.get("name");
        String fullName = nameClaim instanceof String s && !s.isBlank()
                ? s.trim()
                : (email != null ? email.split("@")[0] : "Google User");

        return new VerifiedGoogleIdentity(subject, email, emailVerified, fullName);
    }
}
