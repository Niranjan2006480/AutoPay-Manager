package com.autopaymanager.dto.request;

import com.autopaymanager.entity.BillingCycle;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public class FreeTrialRequest {

    @NotBlank(message = "Merchant name is required")
    @Size(max = 255)
    private String merchantName;

    @Size(max = 500)
    private String description;

    @Size(max = 64)
    private String category;

    @NotNull(message = "Trial start date is required")
    private LocalDate trialStartDate;

    private LocalDate trialExpiryDate;

    @Min(value = 1, message = "Duration days must be at least 1")
    private Integer durationDays;

    @NotNull(message = "First paid amount is required")
    @Positive(message = "First paid amount must be greater than zero")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal firstPaidAmount;

    @Size(max = 10)
    private String currency;

    @NotNull(message = "Billing frequency is required")
    private BillingCycle billingCycle;

    @Min(value = 1)
    private Integer customIntervalDays;

    @NotBlank(message = "Payment method is required")
    @Size(max = 255)
    private String paymentMethod;

    @Size(max = 1000)
    private String notes;

    public FreeTrialRequest() {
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

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
