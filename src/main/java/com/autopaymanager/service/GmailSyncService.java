package com.autopaymanager.service;

import com.autopaymanager.config.GoogleIntegrationProperties;
import com.autopaymanager.entity.DetectionReviewStatus;
import com.autopaymanager.entity.GmailConnection;
import com.autopaymanager.entity.GmailConnectionStatus;
import com.autopaymanager.entity.GmailProcessedMessage;
import com.autopaymanager.entity.GmailSyncHistory;
import com.autopaymanager.entity.SubscriptionDetection;
import com.autopaymanager.entity.SubscriptionEvidence;
import com.autopaymanager.repository.GmailConnectionRepository;
import com.autopaymanager.repository.GmailProcessedMessageRepository;
import com.autopaymanager.repository.GmailSyncHistoryRepository;
import com.autopaymanager.repository.SubscriptionDetectionRepository;
import com.autopaymanager.repository.SubscriptionEvidenceRepository;
import com.autopaymanager.service.GmailApiService.GmailAuthRevokedException;
import com.autopaymanager.service.GmailApiService.GmailMessageSummary;
import com.autopaymanager.service.GmailApiService.GmailQuotaExceededException;
import com.autopaymanager.service.GmailApiService.MessageListPage;
import com.autopaymanager.service.SubscriptionExtractionEngine.ExtractedSubscription;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates idempotent Gmail synchronization with per-user concurrency protection,
 * duplicate message tracking, quota/revocation handling, and subscription extraction.
 * Never logs raw tokens or email body content.
 */
@Service
public class GmailSyncService {

    private static final Logger log = LoggerFactory.getLogger(GmailSyncService.class);

    private final Set<Long> activeSyncUsers = ConcurrentHashMap.newKeySet();

    private final GoogleIntegrationProperties properties;
    private final GmailConnectionRepository connectionRepository;
    private final GmailSyncHistoryRepository syncHistoryRepository;
    private final GmailProcessedMessageRepository processedMessageRepository;
    private final SubscriptionDetectionRepository detectionRepository;
    private final SubscriptionEvidenceRepository evidenceRepository;
    private final GmailTokenService tokenService;
    private final GmailApiService gmailApiService;
    private final SubscriptionExtractionEngine extractionEngine;

    public GmailSyncService(GoogleIntegrationProperties properties,
                            GmailConnectionRepository connectionRepository,
                            GmailSyncHistoryRepository syncHistoryRepository,
                            GmailProcessedMessageRepository processedMessageRepository,
                            SubscriptionDetectionRepository detectionRepository,
                            SubscriptionEvidenceRepository evidenceRepository,
                            GmailTokenService tokenService,
                            GmailApiService gmailApiService,
                            SubscriptionExtractionEngine extractionEngine) {
        this.properties = properties;
        this.connectionRepository = connectionRepository;
        this.syncHistoryRepository = syncHistoryRepository;
        this.processedMessageRepository = processedMessageRepository;
        this.detectionRepository = detectionRepository;
        this.evidenceRepository = evidenceRepository;
        this.tokenService = tokenService;
        this.gmailApiService = gmailApiService;
        this.extractionEngine = extractionEngine;
    }

    public Map<String, Object> syncForUser(Long userId, String syncType, Integer daysBackOverride) {
        if (!activeSyncUsers.add(userId)) {
            throw new IllegalStateException("A Gmail sync is already running for your account. Please wait a moment.");
        }
        try {
            return executeSync(userId, syncType != null ? syncType : "MANUAL", daysBackOverride);
        } finally {
            activeSyncUsers.remove(userId);
        }
    }

    public void syncAllConnectedUsers() {
        List<GmailConnection> activeConnections =
                connectionRepository.findByConnectionStatus(GmailConnectionStatus.CONNECTED);
        for (GmailConnection conn : activeConnections) {
            Long userId = conn.getUser() != null ? conn.getUser().getId() : null;
            if (userId == null) continue;
            try {
                syncForUser(userId, "SCHEDULED", null);
            } catch (Exception ex) {
                // Keep processing remaining users even if one fails
                log.warn("Scheduled Gmail sync skipped for user {}: {}", userId, ex.getMessage());
            }
        }
    }

    @Transactional
    protected Map<String, Object> executeSync(Long userId, String syncType, Integer daysBackOverride) {
        GmailConnection connection = connectionRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Gmail is not connected for this account."));

        if (connection.getConnectionStatus() != GmailConnectionStatus.CONNECTED) {
            throw new IllegalStateException("Gmail connection status is " + connection.getConnectionStatus()
                    + ". Please reconnect Gmail in Settings.");
        }

        int daysBack = (daysBackOverride != null && daysBackOverride >= 1 && daysBackOverride <= 365)
                ? daysBackOverride
                : (connection.getSyncDaysBack() != null ? connection.getSyncDaysBack() : properties.getDefaultSyncDays());
        connection.setSyncDaysBack(daysBack);
        connection.setLastSyncAt(LocalDateTime.now());
        connectionRepository.save(connection);

        GmailSyncHistory history = new GmailSyncHistory();
        history.setUser(connection.getUser());
        history.setGmailConnection(connection);
        history.setSyncType(syncType);
        history.setStatus("RUNNING");
        history = syncHistoryRepository.save(history);

        int scanned = 0;
        int processed = 0;
        int created = 0;
        int skipped = 0;

        try {
            String accessToken = tokenService.getValidAccessToken(connection);
            MessageListPage page = gmailApiService.listCandidateMessageIds(
                    accessToken,
                    connection.getHistoryCursor(),
                    daysBack,
                    properties.getMaxMessagesPerSync()
            );

            List<String> messageIds = page.messageIds() != null ? page.messageIds() : List.of();
            scanned = messageIds.size();

            for (String messageId : messageIds) {
                if (processedMessageRepository.existsByGmailConnectionIdAndGmailMessageId(connection.getId(), messageId)) {
                    skipped++;
                    continue;
                }

                GmailMessageSummary msg = gmailApiService.fetchMessageMinimal(accessToken, messageId);
                processed++;

                Optional<ExtractedSubscription> extractedOpt = extractionEngine.extract(msg);
                String procStatus = "IGNORED";

                if (extractedOpt.isPresent()) {
                    ExtractedSubscription ext = extractedOpt.get();
                    String dedupeKey = "gmail:" + userId + ":" + messageId;
                    if (!detectionRepository.existsByDedupeKey(dedupeKey)) {
                        SubscriptionDetection detection = new SubscriptionDetection();
                        detection.setUser(connection.getUser());
                        detection.setGmailConnection(connection);
                        detection.setMerchantName(ext.merchantName());
                        detection.setDetectedAmount(ext.amount());
                        detection.setCurrency(ext.currency());
                        detection.setEmailSubject(truncate(msg.subject(), 490));
                        detection.setSender(truncate(msg.from(), 250));
                        detection.setReceivedDate(msg.receivedDate());
                        detection.setPaymentDate(ext.paymentDate());
                        detection.setBillingCycle(ext.billingCycle());
                        detection.setNextPaymentDate(ext.nextPaymentDate());
                        detection.setTrialExpiryDate(ext.trialExpiryDate());
                        detection.setPreviousAmount(ext.previousAmount());
                        detection.setPaymentIndicator(ext.paymentIndicator());
                        detection.setDetectionType(ext.detectionType());
                        detection.setConfidenceScore(ext.confidenceScore());
                        detection.setExtractionStatus(ext.extractionStatus());
                        detection.setReviewStatus(DetectionReviewStatus.PENDING);
                        detection.setSourceMessageId(messageId);
                        detection.setDedupeKey(dedupeKey);
                        SubscriptionDetection savedDetection = detectionRepository.save(detection);

                        SubscriptionEvidence evidence = new SubscriptionEvidence();
                        evidence.setDetection(savedDetection);
                        evidence.setUser(connection.getUser());
                        evidence.setEvidenceType(ext.evidenceType());
                        evidence.setSourceMessageId(messageId);
                        evidence.setSourceSender(truncate(msg.from(), 250));
                        evidence.setSourceSubject(truncate(msg.subject(), 490));
                        evidence.setSourceDate(msg.receivedDate());
                        evidence.setExtractedSnippet(truncate(ext.evidenceSnippet(), 790));
                        evidence.setMatchedRule(truncate(ext.matchedRule(), 120));
                        evidenceRepository.save(evidence);

                        created++;
                        procStatus = "DETECTED";
                    } else {
                        skipped++;
                        procStatus = "DUPLICATE";
                    }
                }

                GmailProcessedMessage pm = new GmailProcessedMessage();
                pm.setUser(connection.getUser());
                pm.setGmailConnection(connection);
                pm.setGmailMessageId(messageId);
                pm.setThreadId(msg.threadId());
                pm.setInternalDateMs(msg.internalDateMs());
                pm.setProcessingStatus(procStatus);
                processedMessageRepository.save(pm);
            }

            if (page.nextHistoryId() != null && !page.nextHistoryId().isBlank()) {
                connection.setHistoryCursor(page.nextHistoryId());
            }
            connection.setLastSuccessfulSyncAt(LocalDateTime.now());
            connection.setLastSyncError(null);
            connectionRepository.save(connection);

            history.setStatus("SUCCESS");
            history.setMessagesScanned(scanned);
            history.setMessagesProcessed(processed);
            history.setDetectionsCreated(created);
            history.setDuplicatesSkipped(skipped);
            history.setFinishedAt(LocalDateTime.now());
            syncHistoryRepository.save(history);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("status", "SUCCESS");
            result.put("syncHistoryId", history.getId());
            result.put("messagesScanned", scanned);
            result.put("messagesProcessed", processed);
            result.put("detectionsCreated", created);
            result.put("duplicatesSkipped", skipped);
            result.put("historyCursorRecovered", page.historyCursorExpired());
            return result;

        } catch (GmailAuthRevokedException ex) {
            tokenService.markReauthRequired(connection, ex.getMessage());
            return failHistory(history, scanned, processed, created, skipped, "REAUTH_REQUIRED", ex.getMessage());
        } catch (GmailQuotaExceededException ex) {
            connection.setLastSyncError(truncate(ex.getMessage(), 490));
            connectionRepository.save(connection);
            return failHistory(history, scanned, processed, created, skipped, "QUOTA_EXCEEDED", ex.getMessage());
        } catch (Exception ex) {
            String msg = ex.getMessage() != null ? ex.getMessage() : "Gmail synchronization failed";
            connection.setLastSyncError(truncate(msg, 490));
            connectionRepository.save(connection);
            return failHistory(history, scanned, processed, created, skipped, "FAILED", msg);
        }
    }

    private Map<String, Object> failHistory(GmailSyncHistory history, int scanned, int processed,
                                            int created, int skipped, String status, String error) {
        history.setStatus(status);
        history.setMessagesScanned(scanned);
        history.setMessagesProcessed(processed);
        history.setDetectionsCreated(created);
        history.setDuplicatesSkipped(skipped);
        history.setErrorMessage(truncate(error, 490));
        history.setFinishedAt(LocalDateTime.now());
        syncHistoryRepository.save(history);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", status);
        result.put("syncHistoryId", history.getId());
        result.put("messagesScanned", scanned);
        result.put("messagesProcessed", processed);
        result.put("detectionsCreated", created);
        result.put("duplicatesSkipped", skipped);
        result.put("error", error);
        return result;
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }
}
