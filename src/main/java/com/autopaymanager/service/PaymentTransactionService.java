package com.autopaymanager.service;

import com.autopaymanager.dto.request.CreateTransactionRequest;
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
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service class for recording and reading autopay payment transactions.
 * All operations enforce user ownership through the linked Autopay record.
 */
@Service
public class PaymentTransactionService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final AutopayRepository autopayRepository;

    public PaymentTransactionService(PaymentTransactionRepository paymentTransactionRepository,
                                     AutopayRepository autopayRepository) {
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.autopayRepository = autopayRepository;
    }

    /**
     * Saves a payment transaction after checking autopay existence and user ownership.
     * When status is SUCCESSFUL, updates ONLY autopay.lastPaymentDate and intentionally
     * leaves autopay.nextPaymentDate unchanged.
     */
    @Transactional
    public PaymentTransaction addTransaction(Long autopayId, Long userId, PaymentTransaction transaction) {
        if (autopayId == null || userId == null || transaction == null) {
            throw new IllegalArgumentException("Autopay ID, User ID, and transaction details cannot be null");
        }

        Autopay autopay = autopayRepository.findById(autopayId)
                .orElseThrow(() -> new ResourceNotFoundException("Autopay not found with id: " + autopayId));

        if (!autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Autopay does not belong to user id: " + userId);
        }

        if (transaction.getAmount() == null || transaction.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transaction amount must be greater than zero");
        }
        if (transaction.getTransactionStatus() == null) {
            throw new IllegalArgumentException("Transaction status is required");
        }
        if (transaction.getTransactionReference() == null || transaction.getTransactionReference().isBlank()) {
            throw new IllegalArgumentException("Transaction reference is required");
        }

        if (transaction.getTransactionDate() == null) {
            transaction.setTransactionDate(LocalDate.now());
        }

        transaction.setTransactionReference(transaction.getTransactionReference().trim());
        transaction.setAutopay(autopay);

        PaymentTransaction savedTransaction = paymentTransactionRepository.save(transaction);

        // Rule: update lastPaymentDate on success, without shifting nextPaymentDate automatically.
        if (savedTransaction.getTransactionStatus() == TransactionStatus.SUCCESSFUL) {
            autopay.setLastPaymentDate(savedTransaction.getTransactionDate());
            autopayRepository.save(autopay);
        }

        return savedTransaction;
    }

    /**
     * Records a new payment transaction submitted via REST API and returns its response DTO.
     */
    @Transactional
    public PaymentTransactionResponse addTransactionDto(CreateTransactionRequest request, Long userId) {
        if (request == null) {
            throw new IllegalArgumentException("Transaction request body cannot be null");
        }

        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setAmount(request.getAmount());
        transaction.setTransactionDate(request.getTransactionDate());
        transaction.setTransactionStatus(request.getTransactionStatus());
        transaction.setTransactionReference(request.getTransactionReference());

        PaymentTransaction saved = addTransaction(request.getAutopayId(), userId, transaction);
        return PaymentTransactionResponse.fromEntity(saved);
    }

    /**
     * Returns raw transaction entities for an autopay ordered newest first.
     */
    @Transactional(readOnly = true)
    public List<PaymentTransaction> getTransactionsByAutopayId(Long autopayId) {
        if (autopayId == null) {
            throw new IllegalArgumentException("Autopay ID cannot be null");
        }
        return paymentTransactionRepository.findByAutopayIdOrderByTransactionDateDesc(autopayId);
    }

    /**
     * Returns all payment transactions belonging to the logged-in user across every autopay.
     */
    @Transactional(readOnly = true)
    public List<PaymentTransactionResponse> getAllTransactionsForUser(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        List<PaymentTransaction> transactions =
                paymentTransactionRepository.findByAutopayUserIdOrderByTransactionDateDescIdDesc(userId);
        return toResponseList(transactions);
    }

    /**
     * Returns transaction DTOs for a single autopay after checking ownership.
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

        List<PaymentTransaction> transactions =
                paymentTransactionRepository.findByAutopayIdOrderByTransactionDateDesc(autopayId);
        return toResponseList(transactions);
    }

    /**
     * Returns one transaction DTO by ID after checking ownership through its autopay.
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

    private List<PaymentTransactionResponse> toResponseList(List<PaymentTransaction> transactions) {
        List<PaymentTransactionResponse> responses = new ArrayList<>();
        for (PaymentTransaction transaction : transactions) {
            responses.add(PaymentTransactionResponse.fromEntity(transaction));
        }
        return responses;
    }
}
