package com.autopaymanager.service;

import com.autopaymanager.dto.response.PaymentTransactionResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.PaymentTransaction;
import com.autopaymanager.entity.TransactionStatus;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.PaymentTransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentTransactionService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final AutopayRepository autopayRepository;

    // Constructor injection
    public PaymentTransactionService(PaymentTransactionRepository paymentTransactionRepository,
                                   AutopayRepository autopayRepository) {
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.autopayRepository = autopayRepository;
    }

    /**
     * Adds a transaction for an autopay.
     * Verifies user ownership, validates amount, saves transaction, and updates lastPaymentDate if successful.
     */
    @Transactional
    public PaymentTransaction addTransaction(Long autopayId, Long userId, PaymentTransaction transaction) {
        if (autopayId == null || userId == null || transaction == null) {
            throw new IllegalArgumentException("Autopay ID, User ID, and transaction details cannot be null");
        }

        Autopay autopay = autopayRepository.findById(autopayId)
                .orElseThrow(() -> new ResourceNotFoundException("Autopay not found with id: " + autopayId));

        // Verify that the autopay belongs to the given user
        if (!autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Autopay does not belong to user id: " + userId);
        }

        // Validate amount
        if (transaction.getAmount() == null || transaction.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transaction amount must be greater than zero");
        }

        // Default transaction date to today if not provided
        if (transaction.getTransactionDate() == null) {
            transaction.setTransactionDate(LocalDate.now());
        }

        // Assign autopay relationship
        transaction.setAutopay(autopay);

        PaymentTransaction savedTransaction = paymentTransactionRepository.save(transaction);

        // If the transaction is SUCCESSFUL, update autopay's lastPaymentDate
        if (savedTransaction.getTransactionStatus() == TransactionStatus.SUCCESSFUL) {
            autopay.setLastPaymentDate(savedTransaction.getTransactionDate());
            autopayRepository.save(autopay);
        }

        return savedTransaction;
    }

    /**
     * Returns transactions for an autopay ordered newest first.
     */
    @Transactional(readOnly = true)
    public List<PaymentTransaction> getTransactionsByAutopayId(Long autopayId) {
        if (autopayId == null) {
            throw new IllegalArgumentException("Autopay ID cannot be null");
        }
        return paymentTransactionRepository.findByAutopayIdOrderByTransactionDateDesc(autopayId);
    }

    /**
     * Returns transaction DTOs for an autopay after verifying that the autopay belongs to userId.
     */
    @Transactional(readOnly = true)
    public List<PaymentTransactionResponse> getTransactionsByAutopayIdForUser(Long autopayId, Long userId) {
        if (autopayId == null || userId == null) {
            throw new IllegalArgumentException("Autopay ID and User ID cannot be null");
        }

        Autopay autopay = autopayRepository.findById(autopayId)
                .orElseThrow(() -> new ResourceNotFoundException("Autopay not found with id: " + autopayId));

        if (!autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Autopay does not belong to user id: " + userId);
        }

        return paymentTransactionRepository.findByAutopayIdOrderByTransactionDateDesc(autopayId).stream()
                .map(PaymentTransactionResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves a single transaction DTO by ID after verifying ownership through its associated autopay.
     */
    @Transactional(readOnly = true)
    public PaymentTransactionResponse getTransactionByIdForUser(Long transactionId, Long userId) {
        if (transactionId == null || userId == null) {
            throw new IllegalArgumentException("Transaction ID and User ID cannot be null");
        }

        PaymentTransaction transaction = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found with id: " + transactionId));

        Autopay autopay = transaction.getAutopay();
        if (autopay == null || autopay.getUser() == null || !autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Transaction does not belong to user id: " + userId);
        }

        return PaymentTransactionResponse.fromEntity(transaction);
    }
}
