package com.autopaymanager.service;

import com.autopaymanager.config.GoogleIntegrationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically synchronizes connected Gmail accounts for subscription discovery.
 * Runs only when app.gmail.sync-enabled=true and Gmail OAuth credentials are configured.
 */
@Component
public class GmailSyncScheduler {

    private final GoogleIntegrationProperties properties;
    private final GmailSyncService gmailSyncService;

    public GmailSyncScheduler(GoogleIntegrationProperties properties, GmailSyncService gmailSyncService) {
        this.properties = properties;
        this.gmailSyncService = gmailSyncService;
    }

    @Scheduled(cron = "${app.gmail.sync-cron:0 0 */6 * * *}", zone = "Asia/Kolkata")
    public void runScheduledGmailSync() {
        if (!properties.isGmailSyncEnabled() || !properties.isGmailOAuthConfigured()) {
            return;
        }
        gmailSyncService.syncAllConnectedUsers();
    }
}
