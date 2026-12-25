package com.autopaymanager.dto.response;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Response DTO representing an Autopay subscription without exposing the full User entity.
 */
public class AutopayResponse {

    private Long id;
    private String merchantName;
    private String description;
    private String category;
    private BigDecimal amount;
    private String currency;
    private BillingCycle billingCycle;
    private Integer customIntervalDays;
    private LocalDate startDate;
    private LocalDate nextPaymentDate;
    private LocalDate lastPaymentDate;
    private String paymentMethod;
    private AutopayStatus status;
    private String notes;
    private BigDecimal monthlyEquivalent;
    private BigDecimal yearlyEquivalent;
    private boolean overdue;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long userId;

    public AutopayResponse() {
    }

    /**
     * Maps an Autopay entity to an AutopayResponse DTO inside an active persistence context.
     *
     * @param autopay the Autopay entity
     * @return mapped AutopayResponse
     */
    public static AutopayResponse fromEntity(Autopay autopay) {
        AutopayResponse response = new AutopayResponse();
        response.setId(autopay.getId());
        response.setMerchantName(autopay.getMerchantName());
        response.setDescription(autopay.getDescription());
        response.setCategory(autopay.getCategory() != null ? autopay.getCategory() : "Other");
        response.setAmount(autopay.getAmount());
        response.setCurrency(autopay.getCurrency() != null ? autopay.getCurrency() : "INR");
        response.setBillingCycle(autopay.getBillingCycle());
        response.setCustomIntervalDays(autopay.getCustomIntervalDays());
        response.setStartDate(autopay.getStartDate());
        response.setNextPaymentDate(autopay.getNextPaymentDate());
        response.setLastPaymentDate(autopay.getLastPaymentDate());
        response.setPaymentMethod(autopay.getPaymentMethod());
        response.setStatus(autopay.getStatus());
        response.setNotes(autopay.getNotes());
        response.setCreatedAt(autopay.getCreatedAt());
        response.setUpdatedAt(autopay.getUpdatedAt());
        response.setUserId(autopay.getUser() != null ? autopay.getUser().getId() : null);
        response.setOverdue(autopay.getStatus() == AutopayStatus.ACTIVE
                && autopay.getNextPaymentDate() != null
                && autopay.getNextPaymentDate().isBefore(LocalDate.now()));
        return response;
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

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BillingCycle getBillingCycle() {
        return billingCycle;
    }

    public void setBillingCycle(BillingCycle billingCycle) {
        this.billingCycle = billingCycle;
    }

    public LocalDate getNextPaymentDate() {
        return nextPaymentDate;
    }

    public void setNextPaymentDate(LocalDate nextPaymentDate) {
        this.nextPaymentDate = nextPaymentDate;
    }

    public LocalDate getLastPaymentDate() {
        return lastPaymentDate;
    }

    public void setLastPaymentDate(LocalDate lastPaymentDate) {
        this.lastPaymentDate = lastPaymentDate;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public AutopayStatus getStatus() {
        return status;
    }

    public void setStatus(AutopayStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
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

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public Integer getCustomIntervalDays() {
        return customIntervalDays;
    }

    public void setCustomIntervalDays(Integer customIntervalDays) {
        this.customIntervalDays = customIntervalDays;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public BigDecimal getMonthlyEquivalent() {
        return monthlyEquivalent;
    }

    public void setMonthlyEquivalent(BigDecimal monthlyEquivalent) {
        this.monthlyEquivalent = monthlyEquivalent;
    }

    public BigDecimal getYearlyEquivalent() {
        return yearlyEquivalent;
    }

    public void setYearlyEquivalent(BigDecimal yearlyEquivalent) {
        this.yearlyEquivalent = yearlyEquivalent;
    }

    public boolean isOverdue() {
        return overdue;
    }

    public void setOverdue(boolean overdue) {
        this.overdue = overdue;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
