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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "free_trials")
public class FreeTrial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @NotBlank
    @Column(name = "merchant_name", nullable = false)
    private String merchantName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "category", nullable = false, length = 64)
    private String category = "Other";

    @NotNull
    @Column(name = "trial_start_date", nullable = false)
    private LocalDate trialStartDate;

    @NotNull
    @Column(name = "trial_expiry_date", nullable = false)
    private LocalDate trialExpiryDate;

    @Column(name = "duration_days")
    private Integer durationDays;

    @NotNull
    @Positive
    @Column(name = "first_paid_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal firstPaidAmount;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency = "INR";

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "billing_cycle", nullable = false, length = 32)
    private BillingCycle billingCycle;

    @Column(name = "custom_interval_days")
    private Integer customIntervalDays;

    @NotBlank
    @Column(name = "payment_method", nullable = false)
    private String paymentMethod;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private TrialStatus status = TrialStatus.ACTIVE;

    @Column(name = "notes", length = 1000)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "converted_autopay_id")
    private Autopay convertedAutopay;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public FreeTrial() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        this.updatedAt = this.createdAt;
        if (this.status == null) {
            this.status = TrialStatus.ACTIVE;
        }
        if (this.category == null || this.category.isBlank()) {
            this.category = "Other";
        }
        if (this.currency == null || this.currency.isBlank()) {
            this.currency = "INR";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.category == null || this.category.isBlank()) {
            this.category = "Other";
        }
        if (this.currency == null || this.currency.isBlank()) {
            this.currency = "INR";
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getMerchantName() {
        return merchantName;
    }

    public void setMerchantName(String merchantName) {
        this.merchantName = merchantName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public LocalDate getTrialStartDate() {
        return trialStartDate;
    }

    public void setTrialStartDate(LocalDate trialStartDate) {
        this.trialStartDate = trialStartDate;
    }

    public LocalDate getTrialExpiryDate() {
        return trialExpiryDate;
    }

    public void setTrialExpiryDate(LocalDate trialExpiryDate) {
        this.trialExpiryDate = trialExpiryDate;
    }

    public Integer getDurationDays() {
        return durationDays;
    }

    public void setDurationDays(Integer durationDays) {
        this.durationDays = durationDays;
    }

    public BigDecimal getFirstPaidAmount() {
        return firstPaidAmount;
    }

    public void setFirstPaidAmount(BigDecimal firstPaidAmount) {
        this.firstPaidAmount = firstPaidAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BillingCycle getBillingCycle() {
        return billingCycle;
    }

    public void setBillingCycle(BillingCycle billingCycle) {
        this.billingCycle = billingCycle;
    }

    public Integer getCustomIntervalDays() {
        return customIntervalDays;
    }

    public void setCustomIntervalDays(Integer customIntervalDays) {
        this.customIntervalDays = customIntervalDays;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public TrialStatus getStatus() {
        return status;
    }

    public void setStatus(TrialStatus status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Autopay getConvertedAutopay() {
        return convertedAutopay;
    }

    public void setConvertedAutopay(Autopay convertedAutopay) {
        this.convertedAutopay = convertedAutopay;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
