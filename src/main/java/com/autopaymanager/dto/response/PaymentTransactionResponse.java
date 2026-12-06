package com.autopaymanager.dto.response;

import com.autopaymanager.entity.PaymentTransaction;
import com.autopaymanager.entity.TransactionStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Response DTO representing a PaymentTransaction record and its associated autopay summary fields.
 */
public class PaymentTransactionResponse {

    private Long id;
    private Long autopayId;
    private String merchantName;
    private BigDecimal amount;
    private LocalDate transactionDate;
    private TransactionStatus transactionStatus;
    private String transactionReference;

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
        }
        response.setAmount(transaction.getAmount());
        response.setTransactionDate(transaction.getTransactionDate());
        response.setTransactionStatus(transaction.getTransactionStatus());
        response.setTransactionReference(transaction.getTransactionReference());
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
}
