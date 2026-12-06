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
    private BigDecimal amount;
    private BillingCycle billingCycle;
    private LocalDate nextPaymentDate;
    private LocalDate lastPaymentDate;
    private String paymentMethod;
    private AutopayStatus status;
    private LocalDateTime createdAt;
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
        response.setAmount(autopay.getAmount());
        response.setBillingCycle(autopay.getBillingCycle());
        response.setNextPaymentDate(autopay.getNextPaymentDate());
        response.setLastPaymentDate(autopay.getLastPaymentDate());
        response.setPaymentMethod(autopay.getPaymentMethod());
        response.setStatus(autopay.getStatus());
        response.setCreatedAt(autopay.getCreatedAt());
        response.setUserId(autopay.getUser() != null ? autopay.getUser().getId() : null);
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
}
