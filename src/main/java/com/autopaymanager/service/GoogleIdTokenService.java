package com.autopaymanager.service;

/**
 * Verifies Google ID tokens (signature, issuer, audience, expiry) via the official Google Java client.
 */
public interface GoogleIdTokenService {

    record VerifiedGoogleIdentity(
            String subject,
            String email,
            boolean emailVerified,
            String fullName
    ) {
    }

    VerifiedGoogleIdentity verifyIdToken(String idTokenString);
}
