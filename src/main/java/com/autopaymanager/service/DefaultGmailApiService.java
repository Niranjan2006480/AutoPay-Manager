package com.autopaymanager.service;

import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.History;
import com.google.api.services.gmail.model.HistoryMessageAdded;
import com.google.api.services.gmail.model.ListHistoryResponse;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartHeader;
import com.google.api.services.gmail.model.Profile;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Official Gmail API client implementation using gmail.readonly scope only.
 * Applies keyword + date-range filtering, pagination, incremental history sync,
 * 404 history cursor recovery, and 429 quota protection.
 */
@Service
public class DefaultGmailApiService implements GmailApiService {

    private static final String SUBSCRIPTION_SEARCH_QUERY =
            "(subscription OR receipt OR invoice OR renewal OR autopay OR \"auto-pay\" OR \"free trial\" "
                    + "OR \"price change\" OR \"price increase\" OR \"payment confirmation\" "
                    + "OR \"payment failed\" OR \"membership\" OR \"cancelled\" OR \"canceled\" OR billing)";
    private static final int MAX_BODY_CHARS = 12_000;

    @Override
    public MessageListPage listCandidateMessageIds(String accessToken, String historyCursor,
                                                   int daysBack, int maxMessages) {
        Gmail gmail = buildClient(accessToken);
        int boundedMax = Math.max(1, Math.min(maxMessages, 200));

        // Attempt incremental sync first when a history cursor is stored
        if (historyCursor != null && !historyCursor.isBlank()) {
            try {
                return listFromHistory(gmail, historyCursor, boundedMax);
            } catch (GoogleJsonResponseException ex) {
                if (ex.getStatusCode() == 404) {
                    // Cursor expired or invalid: fall back cleanly to bounded search sync
                    MessageListPage fallback = listFromSearch(gmail, daysBack, boundedMax);
                    return new MessageListPage(fallback.messageIds(), fallback.nextHistoryId(), true);
                }
                throw mapGoogleException(ex);
            } catch (IOException ex) {
                throw new IllegalStateException("Network error reading Gmail history");
            }
        }

        return listFromSearch(gmail, daysBack, boundedMax);
    }

    private MessageListPage listFromHistory(Gmail gmail, String historyCursor, int maxMessages) throws IOException {
        Set<String> ids = new LinkedHashSet<>();
        String pageToken = null;
        String latestHistoryId = historyCursor;

        do {
            ListHistoryResponse response = gmail.users().history().list("me")
                    .setStartHistoryId(new BigInteger(historyCursor))
                    .setHistoryTypes(List.of("messageAdded"))
                    .setPageToken(pageToken)
                    .setMaxResults((long) Math.min(100, maxMessages))
                    .execute();

            if (response.getHistoryId() != null) {
                latestHistoryId = response.getHistoryId().toString();
            }
            if (response.getHistory() != null) {
                for (History h : response.getHistory()) {
                    if (h.getMessagesAdded() == null) continue;
                    for (HistoryMessageAdded added : h.getMessagesAdded()) {
                        if (added.getMessage() != null && added.getMessage().getId() != null) {
                            ids.add(added.getMessage().getId());
                            if (ids.size() >= maxMessages) break;
                        }
                    }
                    if (ids.size() >= maxMessages) break;
                }
            }
            pageToken = response.getNextPageToken();
        } while (pageToken != null && ids.size() < maxMessages);

        return new MessageListPage(new ArrayList<>(ids), latestHistoryId, false);
    }

    private MessageListPage listFromSearch(Gmail gmail, int daysBack, int maxMessages) {
        try {
            int safeDays = Math.max(1, Math.min(daysBack, 365));
            String query = SUBSCRIPTION_SEARCH_QUERY + " newer_than:" + safeDays + "d";

            Set<String> ids = new LinkedHashSet<>();
            String pageToken = null;

            do {
                long remaining = maxMessages - ids.size();
                ListMessagesResponse res = gmail.users().messages().list("me")
                        .setQ(query)
                        .setIncludeSpamTrash(false)
                        .setMaxResults(Math.min(100L, remaining))
                        .setPageToken(pageToken)
                        .execute();

                if (res.getMessages() != null) {
                    for (Message m : res.getMessages()) {
                        if (m.getId() != null) {
                            ids.add(m.getId());
                        }
                    }
                }
                pageToken = res.getNextPageToken();
            } while (pageToken != null && ids.size() < maxMessages);

            String currentHistoryId = null;
            try {
                Profile profile = gmail.users().getProfile("me").execute();
                if (profile != null && profile.getHistoryId() != null) {
                    currentHistoryId = profile.getHistoryId().toString();
                }
            } catch (Exception ignored) {
                // Non-fatal: next sync will fall back to search if cursor is missing.
            }

            return new MessageListPage(new ArrayList<>(ids), currentHistoryId, false);
        } catch (GoogleJsonResponseException ex) {
            throw mapGoogleException(ex);
        } catch (IOException ex) {
            throw new IllegalStateException("Network error searching Gmail messages");
        }
    }

    @Override
    public GmailMessageSummary fetchMessageMinimal(String accessToken, String messageId) {
        Gmail gmail = buildClient(accessToken);
        try {
            Message msg = gmail.users().messages().get("me", messageId)
                    .setFormat("full")
                    .execute();

            String from = null;
            String subject = null;
            if (msg.getPayload() != null && msg.getPayload().getHeaders() != null) {
                for (MessagePartHeader h : msg.getPayload().getHeaders()) {
                    if ("From".equalsIgnoreCase(h.getName())) {
                        from = h.getValue();
                    } else if ("Subject".equalsIgnoreCase(h.getName())) {
                        subject = h.getValue();
                    }
                }
            }

            Long internalDateMs = msg.getInternalDate();
            LocalDate receivedDate = internalDateMs != null
                    ? Instant.ofEpochMilli(internalDateMs).atZone(ZoneId.of("Asia/Kolkata")).toLocalDate()
                    : LocalDate.now();

            String plainText = extractPlainText(msg.getPayload());
            if (plainText.length() > MAX_BODY_CHARS) {
                plainText = plainText.substring(0, MAX_BODY_CHARS);
            }
            String snippet = msg.getSnippet() != null ? msg.getSnippet() : "";

            return new GmailMessageSummary(
                    msg.getId(),
                    msg.getThreadId(),
                    internalDateMs,
                    from,
                    subject,
                    receivedDate,
                    snippet,
                    plainText
            );
        } catch (GoogleJsonResponseException ex) {
            throw mapGoogleException(ex);
        } catch (IOException ex) {
            throw new IllegalStateException("Network error retrieving Gmail message");
        }
    }

    private String extractPlainText(MessagePart part) {
        if (part == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        collectTextParts(part, sb, "text/plain");
        if (sb.length() == 0) {
            StringBuilder htmlFallback = new StringBuilder();
            collectTextParts(part, htmlFallback, "text/html");
            String stripped = htmlFallback.toString()
                    .replaceAll("(?s)<script.*?</script>", " ")
                    .replaceAll("(?s)<style.*?</style>", " ")
                    .replaceAll("<[^>]+>", " ")
                    .replaceAll("\\s+", " ")
                    .trim();
            return stripped;
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    private void collectTextParts(MessagePart part, StringBuilder out, String targetMime) {
        if (part == null || out.length() >= MAX_BODY_CHARS) {
            return;
        }
        if (targetMime.equalsIgnoreCase(part.getMimeType())
                && part.getBody() != null
                && part.getBody().getData() != null) {
            try {
                byte[] decoded = Base64.getUrlDecoder().decode(part.getBody().getData());
                out.append(new String(decoded, StandardCharsets.UTF_8)).append('\n');
            } catch (IllegalArgumentException ignored) {
                // Skip malformed body segment
            }
        }
        if (part.getParts() != null) {
            for (MessagePart child : part.getParts()) {
                collectTextParts(child, out, targetMime);
            }
        }
    }

    private Gmail buildClient(String accessToken) {
        GoogleCredentials credentials = GoogleCredentials.create(new AccessToken(accessToken, null));
        return new Gmail.Builder(
                new NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                new HttpCredentialsAdapter(credentials)
        )
                .setApplicationName("AutoPay-Manager")
                .build();
    }

    private RuntimeException mapGoogleException(GoogleJsonResponseException ex) {
        int status = ex.getStatusCode();
        if (status == 401 || status == 403) {
            return new GmailAuthRevokedException("Gmail authorization is invalid or revoked (HTTP " + status + ")");
        }
        if (status == 429) {
            return new GmailQuotaExceededException("Gmail API quota exceeded; will retry on next scheduled sync");
        }
        return new IllegalStateException("Gmail API request failed with HTTP " + status);
    }
}
