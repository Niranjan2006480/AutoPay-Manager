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
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * JPA Entity mapped to the 'payment_transactions' table in MySQL.
 * Records each payment event linked to a parent Autopay (many transactions -> one autopay).
 */
@Entity
@Table(name = "payment_transactions")
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be greater than zero")
    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @NotNull(message = "Transaction date is required")
    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @NotNull(message = "Transaction status is required")
    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_status", nullable = false)
    private TransactionStatus transactionStatus;

    @NotBlank(message = "Transaction reference is required")
    @Column(name = "transaction_reference", nullable = false)
    private String transactionReference;

    // Foreign key 'autopay_id' references autopays(id). Kept LAZY and fetched via @EntityGraph in repository queries.
    @NotNull(message = "Autopay is required")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "autopay_id", nullable = false)
    private Autopay autopay;

    public PaymentTransaction() {
    }

    public PaymentTransaction(BigDecimal amount, LocalDate transactionDate,
                              TransactionStatus transactionStatus, String transactionReference,
                              Autopay autopay) {
        this.amount = amount;
        this.transactionDate = transactionDate;
        this.transactionStatus = transactionStatus;
        this.transactionReference = transactionReference;
        this.autopay = autopay;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Autopay getAutopay() {
        return autopay;
    }

    public void setAutopay(Autopay autopay) {
        this.autopay = autopay;
    }
}
