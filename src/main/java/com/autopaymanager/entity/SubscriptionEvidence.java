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
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "subscription_evidence")
public class SubscriptionEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "detection_id", nullable = false)
    private SubscriptionDetection detection;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "evidence_type", nullable = false, length = 40)
    private String evidenceType;

    @Column(name = "source_message_id", length = 191)
    private String sourceMessageId;

    @Column(name = "source_sender", length = 255)
    private String sourceSender;

    @Column(name = "source_subject", length = 500)
    private String sourceSubject;

    @Column(name = "source_date")
    private LocalDate sourceDate;

    @Column(name = "extracted_snippet", length = 800)
    private String extractedSnippet;

    @Column(name = "matched_rule", length = 128)
    private String matchedRule;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public SubscriptionEvidence() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public SubscriptionDetection getDetection() { return detection; }
    public void setDetection(SubscriptionDetection detection) { this.detection = detection; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getEvidenceType() { return evidenceType; }
    public void setEvidenceType(String evidenceType) { this.evidenceType = evidenceType; }
    public String getSourceMessageId() { return sourceMessageId; }
    public void setSourceMessageId(String sourceMessageId) { this.sourceMessageId = sourceMessageId; }
    public String getSourceSender() { return sourceSender; }
    public void setSourceSender(String sourceSender) { this.sourceSender = sourceSender; }
    public String getSourceSubject() { return sourceSubject; }
    public void setSourceSubject(String sourceSubject) { this.sourceSubject = sourceSubject; }
    public LocalDate getSourceDate() { return sourceDate; }
    public void setSourceDate(LocalDate sourceDate) { this.sourceDate = sourceDate; }
    public String getExtractedSnippet() { return extractedSnippet; }
    public void setExtractedSnippet(String extractedSnippet) { this.extractedSnippet = extractedSnippet; }
    public String getMatchedRule() { return matchedRule; }
    public void setMatchedRule(String matchedRule) { this.matchedRule = matchedRule; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
