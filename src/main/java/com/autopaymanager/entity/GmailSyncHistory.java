package com.autopaymanager.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "gmail_sync_history")
public class GmailSyncHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gmail_connection_id", nullable = false)
    private GmailConnection gmailConnection;

    @Column(name = "sync_type", nullable = false, length = 32)
    private String syncType = "MANUAL";

    @Column(name = "status", nullable = false, length = 32)
    private String status = "RUNNING";

    @Column(name = "messages_scanned", nullable = false)
    private Integer messagesScanned = 0;

    @Column(name = "messages_processed", nullable = false)
    private Integer messagesProcessed = 0;

    @Column(name = "detections_created", nullable = false)
    private Integer detectionsCreated = 0;

    @Column(name = "duplicates_skipped", nullable = false)
    private Integer duplicatesSkipped = 0;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    public GmailSyncHistory() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.startedAt == null) this.startedAt = LocalDateTime.now();
        if (this.messagesScanned == null) this.messagesScanned = 0;
        if (this.messagesProcessed == null) this.messagesProcessed = 0;
        if (this.detectionsCreated == null) this.detectionsCreated = 0;
        if (this.duplicatesSkipped == null) this.duplicatesSkipped = 0;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public GmailConnection getGmailConnection() { return gmailConnection; }
    public void setGmailConnection(GmailConnection gmailConnection) { this.gmailConnection = gmailConnection; }
    public String getSyncType() { return syncType; }
    public void setSyncType(String syncType) { this.syncType = syncType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getMessagesScanned() { return messagesScanned; }
    public void setMessagesScanned(Integer messagesScanned) { this.messagesScanned = messagesScanned; }
    public Integer getMessagesProcessed() { return messagesProcessed; }
    public void setMessagesProcessed(Integer messagesProcessed) { this.messagesProcessed = messagesProcessed; }
    public Integer getDetectionsCreated() { return detectionsCreated; }
    public void setDetectionsCreated(Integer detectionsCreated) { this.detectionsCreated = detectionsCreated; }
    public Integer getDuplicatesSkipped() { return duplicatesSkipped; }
    public void setDuplicatesSkipped(Integer duplicatesSkipped) { this.duplicatesSkipped = duplicatesSkipped; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
    public void setFinishedAt(LocalDateTime finishedAt) { this.finishedAt = finishedAt; }
}
