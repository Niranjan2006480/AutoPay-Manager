package com.autopaymanager.service;

/**
 * Abstraction for Google OAuth 2.0 token exchange, refresh, and revocation.
 * Separated so automated tests can mock Google token endpoints cleanly without live credentials.
 */
public interface GmailTokenExchangeClient {

    record TokenResult(
            String accessToken,
            String refreshToken,
            Long expiresInSeconds,
            String scope,
            String idToken
    ) {
    }

    record GoogleUserInfo(
            String subject,
            String email
    ) {
    }

    TokenResult exchangeAuthorizationCode(String code, String redirectUri);

    TokenResult refreshAccessToken(String refreshToken);

    void revokeToken(String token);

    GoogleUserInfo extractEmailAndSubject(String idToken, String accessToken);
}
