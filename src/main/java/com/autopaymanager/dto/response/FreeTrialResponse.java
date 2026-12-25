package com.autopaymanager.dto.response;

import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.FreeTrial;
import com.autopaymanager.entity.TrialStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public class FreeTrialResponse {

    private Long id;
    private String merchantName;
    private String description;
    private String category;
    private LocalDate trialStartDate;
    private LocalDate trialExpiryDate;
    private Integer durationDays;
    private long daysRemaining;
    private boolean expiringSoon;
    private BigDecimal firstPaidAmount;
    private String currency;
    private BillingCycle billingCycle;
    private Integer customIntervalDays;
    private String paymentMethod;
    private TrialStatus status;
    private String notes;
    private Long convertedAutopayId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public FreeTrialResponse() {
    }

    public static FreeTrialResponse fromEntity(FreeTrial t) {
        FreeTrialResponse r = new FreeTrialResponse();
        r.setId(t.getId());
        r.setMerchantName(t.getMerchantName());
        r.setDescription(t.getDescription());
        r.setCategory(t.getCategory());
        r.setTrialStartDate(t.getTrialStartDate());
        r.setTrialExpiryDate(t.getTrialExpiryDate());
        r.setDurationDays(t.getDurationDays());
        long remaining = t.getTrialExpiryDate() != null
                ? ChronoUnit.DAYS.between(LocalDate.now(), t.getTrialExpiryDate()) : 0;
        r.setDaysRemaining(remaining);
        r.setExpiringSoon(t.getStatus() == TrialStatus.ACTIVE && remaining >= 0 && remaining <= 7);
        r.setFirstPaidAmount(t.getFirstPaidAmount());
        r.setCurrency(t.getCurrency());
        r.setBillingCycle(t.getBillingCycle());
        r.setCustomIntervalDays(t.getCustomIntervalDays());
        r.setPaymentMethod(t.getPaymentMethod());
        r.setStatus(t.getStatus());
        r.setNotes(t.getNotes());
        r.setConvertedAutopayId(t.getConvertedAutopay() != null ? t.getConvertedAutopay().getId() : null);
        r.setCreatedAt(t.getCreatedAt());
        r.setUpdatedAt(t.getUpdatedAt());
        return r;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public long getDaysRemaining() {
        return daysRemaining;
    }

    public void setDaysRemaining(long daysRemaining) {
        this.daysRemaining = daysRemaining;
    }

    public boolean isExpiringSoon() {
        return expiringSoon;
    }

    public void setExpiringSoon(boolean expiringSoon) {
        this.expiringSoon = expiringSoon;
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

    public Long getConvertedAutopayId() {
        return convertedAutopayId;
    }

    public void setConvertedAutopayId(Long convertedAutopayId) {
        this.convertedAutopayId = convertedAutopayId;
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
