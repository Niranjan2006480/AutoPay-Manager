package com.autopaymanager;

import com.autopaymanager.config.GoogleIntegrationProperties;
import com.autopaymanager.entity.AuthProviderType;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.DetectionType;
import com.autopaymanager.entity.GmailConnection;
import com.autopaymanager.entity.GmailConnectionStatus;
import com.autopaymanager.entity.GmailSyncHistory;
import com.autopaymanager.entity.SubscriptionDetection;
import com.autopaymanager.entity.User;
import com.autopaymanager.entity.UserAuthProvider;
import com.autopaymanager.exception.DuplicateResourceException;
import com.autopaymanager.repository.GmailConnectionRepository;
import com.autopaymanager.repository.GmailProcessedMessageRepository;
import com.autopaymanager.repository.GmailSyncHistoryRepository;
import com.autopaymanager.repository.SubscriptionDetectionRepository;
import com.autopaymanager.repository.SubscriptionEvidenceRepository;
import com.autopaymanager.repository.UserAuthProviderRepository;
import com.autopaymanager.repository.UserRepository;
import com.autopaymanager.service.GmailApiService;
import com.autopaymanager.service.GmailApiService.GmailMessageSummary;
import com.autopaymanager.service.GmailApiService.GmailQuotaExceededException;
import com.autopaymanager.service.GmailApiService.MessageListPage;
import com.autopaymanager.service.GmailOAuthStateService;
import com.autopaymanager.service.GmailSyncService;
import com.autopaymanager.service.GmailTokenExchangeClient;
import com.autopaymanager.service.GmailTokenExchangeClient.TokenResult;
import com.autopaymanager.service.GmailTokenService;
import com.autopaymanager.service.GoogleAuthService;
import com.autopaymanager.service.GoogleIdTokenService;
import com.autopaymanager.service.GoogleIdTokenService.VerifiedGoogleIdentity;
import com.autopaymanager.service.SubscriptionExtractionEngine;
import com.autopaymanager.service.SubscriptionExtractionEngine.ExtractedSubscription;
import com.autopaymanager.service.TokenEncryptionService;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pure unit tests verifying Google Sign-In, AES-256-GCM token encryption,
 * OAuth state CSRF/binding, token refresh/revocation, Gmail extraction, and idempotent sync
 * using mocked Google clients (no real credentials or live DB required).
 */
public class GoogleAndGmailUnitTest {

    private String randomBase64Key() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    private GoogleIntegrationProperties propsWithKey(String base64Key) {
        return new GoogleIntegrationProperties(
                "test-signin-client-id.apps.googleusercontent.com",
                "test-oauth-client-id.apps.googleusercontent.com",
                "test-oauth-secret",
                "http://localhost:8080/api/integrations/gmail/callback",
                base64Key,
                "http://localhost:5173",
                true,
                90,
                50
        );
    }

    @Test
    public void testTokenEncryptionRoundTripRandomIvAndTamperProtection() {
        String key = randomBase64Key();
        TokenEncryptionService svc = new TokenEncryptionService(propsWithKey(key));

        String plaintext = "1//0gTEST_REFRESH_TOKEN_XYZ";
        String enc1 = svc.encrypt(plaintext);
        String enc2 = svc.encrypt(plaintext);

        Assertions.assertNotEquals(plaintext, enc1);
        Assertions.assertNotEquals(enc1, enc2, "Random IV must produce distinct ciphertexts");
        Assertions.assertEquals(plaintext, svc.decrypt(enc1));
        Assertions.assertEquals(plaintext, svc.decrypt(enc2));

        // Tampering with ciphertext must fail GCM authentication
        String tampered = enc1.substring(0, enc1.length() - 2) + "AA";
        Assertions.assertThrows(IllegalStateException.class, () -> svc.decrypt(tampered));

        // Wrong key must fail decryption
        TokenEncryptionService wrongKeySvc = new TokenEncryptionService(propsWithKey(randomBase64Key()));
        Assertions.assertThrows(IllegalStateException.class, () -> wrongKeySvc.decrypt(enc1));

        // Missing key must fail cleanly
        TokenEncryptionService missingKeySvc = new TokenEncryptionService(propsWithKey(""));
        Assertions.assertFalse(missingKeySvc.isKeyConfigured());
        Assertions.assertThrows(IllegalStateException.class, () -> missingKeySvc.encrypt("secret"));
    }

    @Test
    public void testGmailOAuthStateBindingOneTimeUseAndReplayRejection() {
        GmailOAuthStateService stateService = new GmailOAuthStateService();
        MockHttpServletRequest req = new MockHttpServletRequest();

        String state = stateService.createState(req, 42L);
        Assertions.assertNotNull(state);
        Assertions.assertTrue(state.length() >= 32);

        // Wrong user rejected (and consumes state)
        Assertions.assertFalse(stateService.validateAndConsume(req, 99L, state));
        // Replay rejected
        Assertions.assertFalse(stateService.validateAndConsume(req, 42L, state));

        // Fresh state works once, then replay fails
        String fresh = stateService.createState(req, 42L);
        Assertions.assertTrue(stateService.validateAndConsume(req, 42L, fresh));
        Assertions.assertFalse(stateService.validateAndConsume(req, 42L, fresh));
    }

    @Test
    public void testGoogleAuthRefusesEmailAutoMergeAndHandlesNewAndExistingSub() {
        GoogleIdTokenService tokenVerifier = mock(GoogleIdTokenService.class);
        UserAuthProviderRepository providerRepo = mock(UserAuthProviderRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        GoogleAuthService service = new GoogleAuthService(tokenVerifier, providerRepo, userRepo, encoder);

        // Case 1: New Google user creates account with passwordLoginEnabled = false
        when(tokenVerifier.verifyIdToken("tok-new"))
                .thenReturn(new VerifiedGoogleIdentity("sub-100", "newuser@gmail.com", true, "New User"));
        when(providerRepo.findByProviderAndProviderSubject(AuthProviderType.GOOGLE, "sub-100"))
                .thenReturn(Optional.empty());
        when(userRepo.findByEmail("newuser@gmail.com")).thenReturn(Optional.empty());
        when(userRepo.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });
        when(providerRepo.save(any(UserAuthProvider.class))).thenAnswer(inv -> inv.getArgument(0));

        GoogleAuthService.GoogleAuthResult created = service.authenticateWithGoogle("tok-new");
        Assertions.assertTrue(created.newlyCreated());
        Assertions.assertFalse(created.user().getPasswordLoginEnabled());

        // Case 2: Existing email account WITHOUT Google link must NOT auto-merge (409 conflict)
        User existingPwdUser = new User("Existing", "existing@gmail.com", encoder.encode("Secret@123"));
        existingPwdUser.setId(2L);
        when(tokenVerifier.verifyIdToken("tok-conflict"))
                .thenReturn(new VerifiedGoogleIdentity("sub-200", "existing@gmail.com", true, "Existing"));
        when(providerRepo.findByProviderAndProviderSubject(AuthProviderType.GOOGLE, "sub-200"))
                .thenReturn(Optional.empty());
        when(userRepo.findByEmail("existing@gmail.com")).thenReturn(Optional.of(existingPwdUser));

        Assertions.assertThrows(DuplicateResourceException.class,
                () -> service.authenticateWithGoogle("tok-conflict"));

        // Case 3: Unlinking Google without a password set must be blocked
        User googleOnly = created.user();
        UserAuthProvider link = new UserAuthProvider();
        link.setUser(googleOnly);
        link.setProvider(AuthProviderType.GOOGLE);
        link.setProviderSubject("sub-100");
        when(userRepo.findById(1L)).thenReturn(Optional.of(googleOnly));
        when(providerRepo.findByUserIdAndProvider(1L, AuthProviderType.GOOGLE)).thenReturn(Optional.of(link));
        Assertions.assertThrows(IllegalStateException.class,
                () -> service.unlinkGoogleFromAuthenticatedUser(1L));
    }

    @Test
    public void testGmailTokenRefreshRevocationAndDisconnect() {
        TokenEncryptionService enc = new TokenEncryptionService(propsWithKey(randomBase64Key()));
        GmailTokenExchangeClient exchangeClient = mock(GmailTokenExchangeClient.class);
        GmailConnectionRepository connRepo = mock(GmailConnectionRepository.class);
        when(connRepo.save(any(GmailConnection.class))).thenAnswer(inv -> inv.getArgument(0));

        GmailTokenService tokenService = new GmailTokenService(enc, exchangeClient, connRepo);

        GmailConnection conn = new GmailConnection();
        conn.setConnectionStatus(GmailConnectionStatus.CONNECTED);
        tokenService.storeEncryptedTokens(conn, "expired-access", "valid-refresh", 3600L, "gmail.readonly");
        conn.setTokenExpiryAt(LocalDateTime.now().minusMinutes(5)); // Force refresh

        when(exchangeClient.refreshAccessToken("valid-refresh"))
                .thenReturn(new TokenResult("fresh-access", null, 3600L, "gmail.readonly", null));

        String refreshedToken = tokenService.getValidAccessToken(conn);
        Assertions.assertEquals("fresh-access", refreshedToken);
        Assertions.assertNotEquals("fresh-access", conn.getEncryptedAccessToken());

        // Revoked refresh token marks REAUTH_REQUIRED
        conn.setTokenExpiryAt(LocalDateTime.now().minusMinutes(5));
        when(exchangeClient.refreshAccessToken("valid-refresh"))
                .thenThrow(new IllegalStateException("REVOKED_OR_INVALID:invalid_grant"));

        Assertions.assertThrows(IllegalStateException.class, () -> tokenService.getValidAccessToken(conn));
        Assertions.assertEquals(GmailConnectionStatus.REAUTH_REQUIRED, conn.getConnectionStatus());

        // Disconnect revokes token and wipes encrypted columns
        tokenService.revokeAndClearTokens(conn);
        verify(exchangeClient).revokeToken("valid-refresh");
        Assertions.assertNull(conn.getEncryptedAccessToken());
        Assertions.assertNull(conn.getEncryptedRefreshToken());
        Assertions.assertEquals(GmailConnectionStatus.DISCONNECTED, conn.getConnectionStatus());
    }

    @Test
    public void testSubscriptionExtractionEngineTemplatesAndRules() {
        SubscriptionExtractionEngine engine = new SubscriptionExtractionEngine();

        // 1. Netflix monthly receipt
        GmailMessageSummary netflix = new GmailMessageSummary(
                "msg-1", "t-1", 1L, "Netflix <info@account.netflix.com>",
                "Your Netflix receipt", LocalDate.of(2026, 12, 1),
                "Thank you for your payment of ₹649.00. Next billing date: 2027-01-01. Monthly plan.",
                ""
        );
        Optional<ExtractedSubscription> res1 = engine.extract(netflix);
        Assertions.assertTrue(res1.isPresent());
        Assertions.assertEquals("Netflix", res1.get().merchantName());
        Assertions.assertEquals(new BigDecimal("649.00"), res1.get().amount());
        Assertions.assertEquals("INR", res1.get().currency());
        Assertions.assertEquals(BillingCycle.MONTHLY, res1.get().billingCycle());
        Assertions.assertEquals(LocalDate.of(2027, 1, 1), res1.get().nextPaymentDate());
        Assertions.assertEquals("EXTRACTED", res1.get().extractionStatus());

        // 2. Price change email
        GmailMessageSummary priceChange = new GmailMessageSummary(
                "msg-2", "t-2", 2L, "Spotify <no-reply@spotify.com>",
                "Important price change to your Spotify subscription", LocalDate.of(2026, 12, 5),
                "Your monthly price is increasing from ₹119.00 to ₹139.00 starting next month.",
                ""
        );
        Optional<ExtractedSubscription> res2 = engine.extract(priceChange);
        Assertions.assertTrue(res2.isPresent());
        Assertions.assertEquals(DetectionType.PRICE_CHANGE, res2.get().detectionType());
        Assertions.assertEquals(new BigDecimal("119.00"), res2.get().previousAmount());
        Assertions.assertEquals(new BigDecimal("139.00"), res2.get().amount());

        // 3. Free trial email
        GmailMessageSummary trial = new GmailMessageSummary(
                "msg-3", "t-3", 3L, "Notion <team@makenotion.com>",
                "Your free trial ends on 2026-12-30", LocalDate.of(2026, 12, 20),
                "Your Notion Plus free trial ends on 2026-12-30. First charge $10.00/month.",
                ""
        );
        Optional<ExtractedSubscription> res3 = engine.extract(trial);
        Assertions.assertTrue(res3.isPresent());
        Assertions.assertEquals(DetectionType.FREE_TRIAL, res3.get().detectionType());
        Assertions.assertEquals(LocalDate.of(2026, 12, 30), res3.get().trialExpiryDate());
        Assertions.assertEquals("USD", res3.get().currency());

        // 4. Unrelated personal email ignored
        GmailMessageSummary unrelated = new GmailMessageSummary(
                "msg-4", "t-4", 4L, "Friend <alice@gmail.com>",
                "Coffee tomorrow?", LocalDate.of(2026, 12, 21),
                "Hey, want to grab coffee at 5pm?",
                ""
        );
        Assertions.assertTrue(engine.extract(unrelated).isEmpty());
    }

    @Test
    public void testGmailSyncDuplicatePreventionAndQuotaHandling() {
        GoogleIntegrationProperties props = propsWithKey(randomBase64Key());
        GmailConnectionRepository connRepo = mock(GmailConnectionRepository.class);
        GmailSyncHistoryRepository histRepo = mock(GmailSyncHistoryRepository.class);
        GmailProcessedMessageRepository procRepo = mock(GmailProcessedMessageRepository.class);
        SubscriptionDetectionRepository detRepo = mock(SubscriptionDetectionRepository.class);
        SubscriptionEvidenceRepository evRepo = mock(SubscriptionEvidenceRepository.class);
        GmailTokenService tokenService = mock(GmailTokenService.class);
        GmailApiService apiService = mock(GmailApiService.class);

        User user = new User("Sync User", "sync@test.com", "hash");
        user.setId(7L);
        GmailConnection conn = new GmailConnection();
        conn.setId(55L);
        conn.setUser(user);
        conn.setConnectionStatus(GmailConnectionStatus.CONNECTED);

        when(connRepo.findByUserId(7L)).thenReturn(Optional.of(conn));
        when(connRepo.save(any(GmailConnection.class))).thenAnswer(inv -> inv.getArgument(0));
        when(histRepo.save(any(GmailSyncHistory.class))).thenAnswer(inv -> {
            GmailSyncHistory h = inv.getArgument(0);
            if (h.getId() == null) h.setId(100L);
            return h;
        });
        when(detRepo.save(any(SubscriptionDetection.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tokenService.getValidAccessToken(conn)).thenReturn("valid-access");

        // Run 1: detects new message, skips already-processed duplicate
        when(apiService.listCandidateMessageIds(anyString(), any(), anyInt(), anyInt()))
                .thenReturn(new MessageListPage(List.of("m-new", "m-dup"), "hist-99", true));
        when(procRepo.existsByGmailConnectionIdAndGmailMessageId(55L, "m-new")).thenReturn(false);
        when(procRepo.existsByGmailConnectionIdAndGmailMessageId(55L, "m-dup")).thenReturn(true);
        when(apiService.fetchMessageMinimal("valid-access", "m-new"))
                .thenReturn(new GmailMessageSummary("m-new", "t1", 1L, "Spotify <no-reply@spotify.com>",
                        "Your Spotify receipt", LocalDate.of(2026, 12, 1),
                        "Payment received ₹119.00 monthly subscription", ""));
        when(detRepo.existsByDedupeKey("gmail:7:m-new")).thenReturn(false);

        GmailSyncService syncService = new GmailSyncService(
                props, connRepo, histRepo, procRepo, detRepo, evRepo,
                tokenService, apiService, new SubscriptionExtractionEngine());

        Map<String, Object> run1 = syncService.syncForUser(7L, "MANUAL", 90);
        Assertions.assertEquals("SUCCESS", run1.get("status"));
        Assertions.assertEquals(2, run1.get("messagesScanned"));
        Assertions.assertEquals(1, run1.get("messagesProcessed"));
        Assertions.assertEquals(1, run1.get("detectionsCreated"));
        Assertions.assertEquals(1, run1.get("duplicatesSkipped"));
        Assertions.assertEquals(true, run1.get("historyCursorRecovered"));
        verify(apiService, never()).fetchMessageMinimal("valid-access", "m-dup");

        // Run 2: quota exceeded is recorded cleanly without crashing
        when(apiService.listCandidateMessageIds(anyString(), any(), anyInt(), anyInt()))
                .thenThrow(new GmailQuotaExceededException("Rate limit exceeded"));
        Map<String, Object> run2 = syncService.syncForUser(7L, "SCHEDULED", 90);
        Assertions.assertEquals("QUOTA_EXCEEDED", run2.get("status"));
    }
}
