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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "gmail_processed_messages",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_gmail_processed_msg",
                columnNames = {"gmail_connection_id", "gmail_message_id"}
        )
)
public class GmailProcessedMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gmail_connection_id", nullable = false)
    private GmailConnection gmailConnection;

    @Column(name = "gmail_message_id", nullable = false, length = 191)
    private String gmailMessageId;

    @Column(name = "thread_id", length = 191)
    private String threadId;

    @Column(name = "internal_date_ms")
    private Long internalDateMs;

    @Column(name = "processing_status", nullable = false, length = 32)
    private String processingStatus = "SKIPPED";

    @Column(name = "processed_at", nullable = false)
    private LocalDateTime processedAt;

    public GmailProcessedMessage() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.processedAt == null) this.processedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public GmailConnection getGmailConnection() { return gmailConnection; }
    public void setGmailConnection(GmailConnection gmailConnection) { this.gmailConnection = gmailConnection; }
    public String getGmailMessageId() { return gmailMessageId; }
    public void setGmailMessageId(String gmailMessageId) { this.gmailMessageId = gmailMessageId; }
    public String getThreadId() { return threadId; }
    public void setThreadId(String threadId) { this.threadId = threadId; }
    public Long getInternalDateMs() { return internalDateMs; }
    public void setInternalDateMs(Long internalDateMs) { this.internalDateMs = internalDateMs; }
    public String getProcessingStatus() { return processingStatus; }
    public void setProcessingStatus(String processingStatus) { this.processingStatus = processingStatus; }
    public LocalDateTime getProcessedAt() { return processedAt; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }
}
