package com.autopaymanager.dto.response;

import com.autopaymanager.entity.PaymentTransaction;
import com.autopaymanager.entity.TransactionStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Response DTO representing a PaymentTransaction record and its associated autopay summary fields.
 */
public class PaymentTransactionResponse {

    private Long id;
    private Long autopayId;
    private Long userId;
    private String merchantName;
    private BigDecimal amount;
    private String currency;
    private LocalDate transactionDate;
    private TransactionStatus transactionStatus;
    private String transactionReference;
    private String paymentMethod;
    private String description;
    private Boolean manualEntry;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public PaymentTransactionResponse() {
    }

    /**
     * Maps a PaymentTransaction entity to a PaymentTransactionResponse DTO.
     *
     * @param transaction the PaymentTransaction entity
     * @return mapped PaymentTransactionResponse
     */
    public static PaymentTransactionResponse fromEntity(PaymentTransaction transaction) {
        PaymentTransactionResponse response = new PaymentTransactionResponse();
        response.setId(transaction.getId());
        if (transaction.getAutopay() != null) {
            response.setAutopayId(transaction.getAutopay().getId());
            response.setMerchantName(transaction.getAutopay().getMerchantName());
            if (transaction.getAutopay().getUser() != null) {
                response.setUserId(transaction.getAutopay().getUser().getId());
            }
            response.setPaymentMethod(
                    transaction.getPaymentMethod() != null && !transaction.getPaymentMethod().isBlank()
                            ? transaction.getPaymentMethod()
                            : transaction.getAutopay().getPaymentMethod()
            );
        } else {
            response.setPaymentMethod(transaction.getPaymentMethod());
        }
        response.setAmount(transaction.getAmount());
        response.setCurrency(transaction.getCurrency() != null ? transaction.getCurrency() : "INR");
        response.setTransactionDate(transaction.getTransactionDate());
        response.setTransactionStatus(transaction.getTransactionStatus());
        response.setTransactionReference(transaction.getTransactionReference());
        response.setDescription(transaction.getDescription());
        response.setManualEntry(transaction.getManualEntry() != null ? transaction.getManualEntry() : Boolean.TRUE);
        response.setCreatedAt(transaction.getCreatedAt());
        response.setUpdatedAt(transaction.getUpdatedAt());
        return response;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAutopayId() {
        return autopayId;
    }

    public void setAutopayId(Long autopayId) {
        this.autopayId = autopayId;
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

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(LocalDate transactionDate) {
        this.transactionDate = transactionDate;
    }

    public TransactionStatus getTransactionStatus() {
        return transactionStatus;
    }

    public void setTransactionStatus(TransactionStatus transactionStatus) {
        this.transactionStatus = transactionStatus;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getManualEntry() {
        return manualEntry;
    }

    public void setManualEntry(Boolean manualEntry) {
        this.manualEntry = manualEntry;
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
