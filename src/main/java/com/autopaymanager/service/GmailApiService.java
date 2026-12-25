package com.autopaymanager.service;

import java.time.LocalDate;
import java.util.List;

/**
 * Abstraction over the official Gmail API for message search, incremental history sync,
 * and minimal message retrieval. Never stores full raw mailboxes or logs email contents.
 */
public interface GmailApiService {

    record GmailMessageSummary(
            String messageId,
            String threadId,
            Long internalDateMs,
            String from,
            String subject,
            LocalDate receivedDate,
            String snippet,
            String plainTextBody
    ) {
    }

    record MessageListPage(
            List<String> messageIds,
            String nextHistoryId,
            boolean historyCursorExpired
    ) {
    }

    class GmailQuotaExceededException extends RuntimeException {
        public GmailQuotaExceededException(String message) {
            super(message);
        }
    }

    class GmailAuthRevokedException extends RuntimeException {
        public GmailAuthRevokedException(String message) {
            super(message);
        }
    }

    MessageListPage listCandidateMessageIds(String accessToken, String historyCursor, int daysBack, int maxMessages);

    GmailMessageSummary fetchMessageMinimal(String accessToken, String messageId);
}
