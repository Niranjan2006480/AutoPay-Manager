package com.autopaymanager.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Candidate subscription or recurring payment signal discovered from Gmail.
 * Kept strictly separate from confirmed Autopay records until the user confirms it.
 */
@Entity
@Table(name = "subscription_detections")
public class SubscriptionDetection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gmail_connection_id")
    private GmailConnection gmailConnection;

    @Column(name = "merchant_name", nullable = false, length = 255)
    private String merchantName;

    @Column(name = "detected_amount", precision = 10, scale = 2)
    private BigDecimal detectedAmount;

    @Column(name = "currency", length = 10)
    private String currency;

    @Column(name = "email_subject", length = 500)
    private String emailSubject;

    @Column(name = "sender", length = 255)
    private String sender;

    @Column(name = "received_date")
    private LocalDate receivedDate;

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_cycle", length = 32)
    private BillingCycle billingCycle;

    @Column(name = "custom_interval_days")
    private Integer customIntervalDays;

    @Column(name = "next_payment_date")
    private LocalDate nextPaymentDate;

    @Column(name = "trial_expiry_date")
    private LocalDate trialExpiryDate;

    @Column(name = "previous_amount", precision = 10, scale = 2)
    private BigDecimal previousAmount;

    @Column(name = "payment_indicator", length = 32)
    private String paymentIndicator;

    @Enumerated(EnumType.STRING)
    @Column(name = "detection_type", nullable = false, length = 40)
    private DetectionType detectionType;

    @Column(name = "confidence_score", nullable = false, precision = 4, scale = 2)
    private BigDecimal confidenceScore;

    @Column(name = "extraction_status", nullable = false, length = 32)
    private String extractionStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 32)
    private DetectionReviewStatus reviewStatus = DetectionReviewStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmed_autopay_id")
    private Autopay confirmedAutopay;

    @Column(name = "source_message_id", length = 191)
    private String sourceMessageId;

    @Column(name = "dedupe_key", unique = true, length = 191)
    private String dedupeKey;

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public SubscriptionDetection() {
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.detectedAt == null) this.detectedAt = now;
        this.updatedAt = now;
        if (this.reviewStatus == null) this.reviewStatus = DetectionReviewStatus.PENDING;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public GmailConnection getGmailConnection() { return gmailConnection; }
    public void setGmailConnection(GmailConnection gmailConnection) { this.gmailConnection = gmailConnection; }
    public String getMerchantName() { return merchantName; }
    public void setMerchantName(String merchantName) { this.merchantName = merchantName; }
    public BigDecimal getDetectedAmount() { return detectedAmount; }
    public void setDetectedAmount(BigDecimal detectedAmount) { this.detectedAmount = detectedAmount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getEmailSubject() { return emailSubject; }
    public void setEmailSubject(String emailSubject) { this.emailSubject = emailSubject; }
    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }
    public LocalDate getReceivedDate() { return receivedDate; }
    public void setReceivedDate(LocalDate receivedDate) { this.receivedDate = receivedDate; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public BillingCycle getBillingCycle() { return billingCycle; }
    public void setBillingCycle(BillingCycle billingCycle) { this.billingCycle = billingCycle; }
    public Integer getCustomIntervalDays() { return customIntervalDays; }
    public void setCustomIntervalDays(Integer customIntervalDays) { this.customIntervalDays = customIntervalDays; }
    public LocalDate getNextPaymentDate() { return nextPaymentDate; }
    public void setNextPaymentDate(LocalDate nextPaymentDate) { this.nextPaymentDate = nextPaymentDate; }
    public LocalDate getTrialExpiryDate() { return trialExpiryDate; }
    public void setTrialExpiryDate(LocalDate trialExpiryDate) { this.trialExpiryDate = trialExpiryDate; }
    public BigDecimal getPreviousAmount() { return previousAmount; }
    public void setPreviousAmount(BigDecimal previousAmount) { this.previousAmount = previousAmount; }
    public String getPaymentIndicator() { return paymentIndicator; }
    public void setPaymentIndicator(String paymentIndicator) { this.paymentIndicator = paymentIndicator; }
    public DetectionType getDetectionType() { return detectionType; }
    public void setDetectionType(DetectionType detectionType) { this.detectionType = detectionType; }
    public BigDecimal getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(BigDecimal confidenceScore) { this.confidenceScore = confidenceScore; }
    public String getExtractionStatus() { return extractionStatus; }
    public void setExtractionStatus(String extractionStatus) { this.extractionStatus = extractionStatus; }
    public DetectionReviewStatus getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(DetectionReviewStatus reviewStatus) { this.reviewStatus = reviewStatus; }
    public Autopay getConfirmedAutopay() { return confirmedAutopay; }
    public void setConfirmedAutopay(Autopay confirmedAutopay) { this.confirmedAutopay = confirmedAutopay; }
    public String getSourceMessageId() { return sourceMessageId; }
    public void setSourceMessageId(String sourceMessageId) { this.sourceMessageId = sourceMessageId; }
    public String getDedupeKey() { return dedupeKey; }
    public void setDedupeKey(String dedupeKey) { this.dedupeKey = dedupeKey; }
    public LocalDateTime getDetectedAt() { return detectedAt; }
    public void setDetectedAt(LocalDateTime detectedAt) { this.detectedAt = detectedAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
