package com.autopaymanager.service;

import com.autopaymanager.entity.GmailConnection;
import com.autopaymanager.entity.GmailConnectionStatus;
import com.autopaymanager.repository.GmailConnectionRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages AES-256-GCM encrypted Gmail access/refresh tokens, automatic access token refresh,
 * and revocation/invalid_grant handling. Never exposes plaintext tokens to callers outside backend services.
 */
@Service
public class GmailTokenService {

    private static final long EXPIRY_BUFFER_SECONDS = 120L;

    private final TokenEncryptionService tokenEncryptionService;
    private final GmailTokenExchangeClient tokenExchangeClient;
    private final GmailConnectionRepository gmailConnectionRepository;

    public GmailTokenService(TokenEncryptionService tokenEncryptionService,
                             GmailTokenExchangeClient tokenExchangeClient,
                             GmailConnectionRepository gmailConnectionRepository) {
        this.tokenEncryptionService = tokenEncryptionService;
        this.tokenExchangeClient = tokenExchangeClient;
        this.gmailConnectionRepository = gmailConnectionRepository;
    }

    public void storeEncryptedTokens(GmailConnection connection,
                                     String accessToken,
                                     String refreshToken,
                                     Long expiresInSeconds,
                                     String grantedScopes) {
        if (accessToken != null && !accessToken.isBlank()) {
            connection.setEncryptedAccessToken(tokenEncryptionService.encrypt(accessToken));
        }
        // Only overwrite refresh token when Google actually returned a new one
        if (refreshToken != null && !refreshToken.isBlank()) {
            connection.setEncryptedRefreshToken(tokenEncryptionService.encrypt(refreshToken));
        }
        long expires = (expiresInSeconds != null && expiresInSeconds > 0) ? expiresInSeconds : 3600L;
        connection.setTokenExpiryAt(LocalDateTime.now().plusSeconds(expires));
        if (grantedScopes != null && !grantedScopes.isBlank()) {
            connection.setGrantedScopes(grantedScopes);
        }
    }

    /**
     * Returns a valid plaintext access token for backend Gmail API calls,
     * refreshing automatically via the encrypted refresh token when expired or near expiry.
     */
    @Transactional
    public String getValidAccessToken(GmailConnection connection) {
        if (connection == null || connection.getConnectionStatus() != GmailConnectionStatus.CONNECTED) {
            throw new IllegalStateException("Gmail connection is not active. Please reconnect Gmail.");
        }

        LocalDateTime expiry = connection.getTokenExpiryAt();
        boolean needsRefresh = connection.getEncryptedAccessToken() == null
                || expiry == null
                || expiry.isBefore(LocalDateTime.now().plusSeconds(EXPIRY_BUFFER_SECONDS));

        if (!needsRefresh) {
            return tokenEncryptionService.decrypt(connection.getEncryptedAccessToken());
        }

        if (connection.getEncryptedRefreshToken() == null || connection.getEncryptedRefreshToken().isBlank()) {
            markReauthRequired(connection, "Gmail authorization expired and no refresh token is available. Please reconnect.");
            throw new IllegalStateException("Gmail authorization expired. Please reconnect Gmail.");
        }

        String refreshToken = tokenEncryptionService.decrypt(connection.getEncryptedRefreshToken());
        try {
            GmailTokenExchangeClient.TokenResult refreshed = tokenExchangeClient.refreshAccessToken(refreshToken);
            storeEncryptedTokens(connection, refreshed.accessToken(), refreshed.refreshToken(),
                    refreshed.expiresInSeconds(), refreshed.scope());
            connection.setLastSyncError(null);
            gmailConnectionRepository.save(connection);
            return refreshed.accessToken();
        } catch (IllegalStateException ex) {
            if (ex.getMessage() != null && ex.getMessage().startsWith("REVOKED_OR_INVALID:")) {
                markReauthRequired(connection, "Gmail access was revoked or expired. Please reconnect Gmail.");
                throw new IllegalStateException("Gmail access was revoked or expired. Please reconnect Gmail.");
            }
            throw ex;
        }
    }

    @Transactional
    public void revokeAndClearTokens(GmailConnection connection) {
        String tokenToRevoke = null;
        try {
            if (connection.getEncryptedRefreshToken() != null) {
                tokenToRevoke = tokenEncryptionService.decrypt(connection.getEncryptedRefreshToken());
            } else if (connection.getEncryptedAccessToken() != null) {
                tokenToRevoke = tokenEncryptionService.decrypt(connection.getEncryptedAccessToken());
            }
        } catch (Exception ignored) {
            // Still clear local encrypted credentials even if key changed
        }

        if (tokenToRevoke != null) {
            tokenExchangeClient.revokeToken(tokenToRevoke);
        }

        connection.setEncryptedAccessToken(null);
        connection.setEncryptedRefreshToken(null);
        connection.setTokenExpiryAt(null);
        connection.setHistoryCursor(null);
        connection.setConnectionStatus(GmailConnectionStatus.DISCONNECTED);
        gmailConnectionRepository.save(connection);
    }

    @Transactional
    public void markReauthRequired(GmailConnection connection, String reason) {
        connection.setConnectionStatus(GmailConnectionStatus.REAUTH_REQUIRED);
        connection.setLastSyncError(reason != null && reason.length() > 490 ? reason.substring(0, 490) : reason);
        gmailConnectionRepository.save(connection);
    }
}
