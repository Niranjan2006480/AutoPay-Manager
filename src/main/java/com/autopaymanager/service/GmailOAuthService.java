package com.autopaymanager.service;

import com.autopaymanager.config.GoogleIntegrationProperties;
import com.autopaymanager.entity.GmailConnection;
import com.autopaymanager.entity.GmailConnectionStatus;
import com.autopaymanager.entity.GmailSyncHistory;
import com.autopaymanager.entity.User;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.repository.GmailConnectionRepository;
import com.autopaymanager.repository.GmailProcessedMessageRepository;
import com.autopaymanager.repository.GmailSyncHistoryRepository;
import com.autopaymanager.repository.SubscriptionDetectionRepository;
import com.autopaymanager.repository.SubscriptionEvidenceRepository;
import com.autopaymanager.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates the separate Gmail OAuth Authorization Code flow (gmail.readonly scope only).
 * Completely independent from Google Sign-In identity management.
 */
@Service
public class GmailOAuthService {

    public static final String REQUIRED_SCOPES = "openid email https://www.googleapis.com/auth/gmail.readonly";
    private static final String GOOGLE_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";

    private final GoogleIntegrationProperties properties;
    private final GmailOAuthStateService stateService;
    private final GmailTokenExchangeClient tokenExchangeClient;
    private final GmailTokenService tokenService;
    private final TokenEncryptionService encryptionService;
    private final GmailConnectionRepository connectionRepository;
    private final GmailSyncHistoryRepository syncHistoryRepository;
    private final GmailProcessedMessageRepository processedMessageRepository;
    private final SubscriptionDetectionRepository detectionRepository;
    private final SubscriptionEvidenceRepository evidenceRepository;
    private final UserRepository userRepository;

    public GmailOAuthService(GoogleIntegrationProperties properties,
                             GmailOAuthStateService stateService,
                             GmailTokenExchangeClient tokenExchangeClient,
                             GmailTokenService tokenService,
                             TokenEncryptionService encryptionService,
                             GmailConnectionRepository connectionRepository,
                             GmailSyncHistoryRepository syncHistoryRepository,
                             GmailProcessedMessageRepository processedMessageRepository,
                             SubscriptionDetectionRepository detectionRepository,
                             SubscriptionEvidenceRepository evidenceRepository,
                             UserRepository userRepository) {
        this.properties = properties;
        this.stateService = stateService;
        this.tokenExchangeClient = tokenExchangeClient;
        this.tokenService = tokenService;
        this.encryptionService = encryptionService;
        this.connectionRepository = connectionRepository;
        this.syncHistoryRepository = syncHistoryRepository;
        this.processedMessageRepository = processedMessageRepository;
        this.detectionRepository = detectionRepository;
        this.evidenceRepository = evidenceRepository;
        this.userRepository = userRepository;
    }

    public Map<String, String> buildAuthorizationUrl(HttpServletRequest request, Long userId) {
        if (!properties.isGmailOAuthConfigured()) {
            throw new IllegalStateException(
                    "Gmail OAuth is not configured (set GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, and GOOGLE_REDIRECT_URI)");
        }
        if (!encryptionService.isKeyConfigured()) {
            throw new IllegalStateException(
                    "GOOGLE_TOKEN_ENCRYPTION_KEY must be a Base64-encoded 32-byte key before connecting Gmail");
        }

        String state = stateService.createState(request, userId);
        String url = GOOGLE_AUTH_ENDPOINT
                + "?client_id=" + encode(properties.getOauthClientId())
                + "&redirect_uri=" + encode(properties.getRedirectUri())
                + "&response_type=code"
                + "&scope=" + encode(REQUIRED_SCOPES)
                + "&access_type=offline"
                + "&prompt=consent"
                + "&include_granted_scopes=false"
                + "&state=" + encode(state);

        Map<String, String> result = new LinkedHashMap<>();
        result.put("authorizationUrl", url);
        result.put("state", state);
        return result;
    }

    @Transactional
    public GmailConnection handleCallback(HttpServletRequest request, Long userId,
                                          String code, String state, String error) {
        if (error != null && !error.isBlank()) {
            throw new IllegalArgumentException("Gmail authorization was cancelled or denied: " + error);
        }
        if (!stateService.validateAndConsume(request, userId, state)) {
            throw new IllegalArgumentException("Invalid or expired OAuth state. Please try connecting Gmail again.");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Missing authorization code from Google callback");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        GmailTokenExchangeClient.TokenResult tokens =
                tokenExchangeClient.exchangeAuthorizationCode(code, properties.getRedirectUri());
        if (tokens.accessToken() == null || tokens.accessToken().isBlank()) {
            throw new IllegalStateException("Google did not return an access token");
        }

        GmailTokenExchangeClient.GoogleUserInfo info =
                tokenExchangeClient.extractEmailAndSubject(tokens.idToken(), tokens.accessToken());

        GmailConnection connection = connectionRepository.findByUserId(userId)
                .orElseGet(() -> {
                    GmailConnection c = new GmailConnection();
                    c.setUser(user);
                    c.setSyncDaysBack(properties.getDefaultSyncDays());
                    return c;
                });

        tokenService.storeEncryptedTokens(connection, tokens.accessToken(), tokens.refreshToken(),
                tokens.expiresInSeconds(), tokens.scope() != null ? tokens.scope() : REQUIRED_SCOPES);

        if (info.email() != null) {
            connection.setGoogleEmail(info.email());
        }
        if (info.subject() != null) {
            connection.setGoogleSubject(info.subject());
        }
        connection.setConnectionStatus(GmailConnectionStatus.CONNECTED);
        connection.setLastSyncError(null);
        return connectionRepository.save(connection);
    }

    /**
     * Returns safe connection status without ever exposing access/refresh tokens.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getStatus(Long userId) {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("configured", properties.isGmailOAuthConfigured() && encryptionService.isKeyConfigured());
        status.put("oauthClientConfigured", properties.isGmailOAuthConfigured());
        status.put("encryptionKeyConfigured", encryptionService.isKeyConfigured());
        status.put("requiredScopes", REQUIRED_SCOPES);

        Optional<GmailConnection> opt = connectionRepository.findByUserId(userId);
        if (opt.isEmpty()) {
            status.put("connected", false);
            status.put("connectionStatus", "DISCONNECTED");
            status.put("googleEmail", null);
            status.put("hasRefreshToken", false);
            status.put("syncDaysBack", properties.getDefaultSyncDays());
            status.put("lastSyncAt", null);
            status.put("lastSuccessfulSyncAt", null);
            status.put("lastSyncError", null);
            return status;
        }

        GmailConnection conn = opt.get();
        status.put("connected", conn.getConnectionStatus() == GmailConnectionStatus.CONNECTED);
        status.put("connectionStatus", conn.getConnectionStatus().name());
        status.put("googleEmail", conn.getGoogleEmail());
        status.put("hasRefreshToken", conn.getEncryptedRefreshToken() != null && !conn.getEncryptedRefreshToken().isBlank());
        status.put("grantedScopes", conn.getGrantedScopes());
        status.put("syncDaysBack", conn.getSyncDaysBack());
        status.put("lastSyncAt", conn.getLastSyncAt());
        status.put("lastSuccessfulSyncAt", conn.getLastSuccessfulSyncAt());
        status.put("lastSyncError", conn.getLastSyncError());
        return status;
    }

    @Transactional
    public Map<String, Object> disconnect(Long userId, boolean deleteDetections) {
        Optional<GmailConnection> opt = connectionRepository.findByUserId(userId);
        if (opt.isPresent()) {
            GmailConnection conn = opt.get();
            tokenService.revokeAndClearTokens(conn);
            processedMessageRepository.deleteByUserId(userId);
            if (deleteDetections) {
                evidenceRepository.deleteByUserId(userId);
                detectionRepository.deleteByUserId(userId);
                syncHistoryRepository.deleteByUserId(userId);
            }
        }
        return getStatus(userId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getSyncHistory(Long userId) {
        List<GmailSyncHistory> records = syncHistoryRepository.findTop20ByUserIdOrderByStartedAtDescIdDesc(userId);
        return records.stream().map(h -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", h.getId());
            m.put("syncType", h.getSyncType());
            m.put("status", h.getStatus());
            m.put("messagesScanned", h.getMessagesScanned());
            m.put("messagesProcessed", h.getMessagesProcessed());
            m.put("detectionsCreated", h.getDetectionsCreated());
            m.put("duplicatesSkipped", h.getDuplicatesSkipped());
            m.put("errorMessage", h.getErrorMessage());
            m.put("startedAt", h.getStartedAt());
            m.put("finishedAt", h.getFinishedAt());
            return m;
        }).toList();
    }

    public String getFrontendRedirectBase() {
        return properties.getFrontendUrl();
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
