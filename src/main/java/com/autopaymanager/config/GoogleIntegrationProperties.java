package com.autopaymanager.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Holds externalized Google Sign-In and Gmail OAuth configuration.
 * Application startup never fails when credentials are absent so local dev/tests run cleanly.
 */
@Component
public class GoogleIntegrationProperties {

    private final String signInClientId;
    private final String oauthClientId;
    private final String oauthClientSecret;
    private final String redirectUri;
    private final String tokenEncryptionKey;
    private final String frontendUrl;
    private final boolean gmailSyncEnabled;
    private final int defaultSyncDays;
    private final int maxMessagesPerSync;

    public GoogleIntegrationProperties(
            @Value("${app.google.signin.client-id:}") String signInClientId,
            @Value("${app.google.oauth.client-id:}") String oauthClientId,
            @Value("${app.google.oauth.client-secret:}") String oauthClientSecret,
            @Value("${app.google.oauth.redirect-uri:http://localhost:8080/api/integrations/gmail/callback}") String redirectUri,
            @Value("${app.google.token-encryption-key:}") String tokenEncryptionKey,
            @Value("${app.frontend.url:http://localhost:5173}") String frontendUrl,
            @Value("${app.gmail.sync-enabled:true}") boolean gmailSyncEnabled,
            @Value("${app.gmail.default-sync-days:90}") int defaultSyncDays,
            @Value("${app.gmail.max-messages-per-sync:50}") int maxMessagesPerSync) {
        this.signInClientId = signInClientId != null ? signInClientId.trim() : "";
        this.oauthClientId = oauthClientId != null ? oauthClientId.trim() : "";
        this.oauthClientSecret = oauthClientSecret != null ? oauthClientSecret.trim() : "";
        this.redirectUri = redirectUri != null ? redirectUri.trim() : "";
        this.tokenEncryptionKey = tokenEncryptionKey != null ? tokenEncryptionKey.trim() : "";
        this.frontendUrl = frontendUrl != null ? frontendUrl.trim().replaceAll("/+$", "") : "http://localhost:5173";
        this.gmailSyncEnabled = gmailSyncEnabled;
        this.defaultSyncDays = Math.max(1, Math.min(defaultSyncDays, 365));
        this.maxMessagesPerSync = Math.max(1, Math.min(maxMessagesPerSync, 200));
    }

    public boolean isGoogleSignInConfigured() {
        return !signInClientId.isBlank();
    }

    public boolean isGmailOAuthConfigured() {
        return !oauthClientId.isBlank() && !oauthClientSecret.isBlank() && !redirectUri.isBlank();
    }

    public String getSignInClientId() { return signInClientId; }
    public String getOauthClientId() { return oauthClientId; }
    public String getOauthClientSecret() { return oauthClientSecret; }
    public String getRedirectUri() { return redirectUri; }
    public String getTokenEncryptionKey() { return tokenEncryptionKey; }
    public String getFrontendUrl() { return frontendUrl; }
    public boolean isGmailSyncEnabled() { return gmailSyncEnabled; }
    public int getDefaultSyncDays() { return defaultSyncDays; }
    public int getMaxMessagesPerSync() { return maxMessagesPerSync; }
}
