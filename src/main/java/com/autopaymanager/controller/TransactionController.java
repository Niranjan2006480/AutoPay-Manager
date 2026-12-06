package com.autopaymanager.controller;

import com.autopaymanager.dto.request.CreateTransactionRequest;
import com.autopaymanager.dto.response.PaymentTransactionResponse;
import com.autopaymanager.service.PaymentTransactionService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for viewing payment history and recording payments for the logged-in user.
 * Every endpoint resolves userId from HttpSession and requires CSRF on POST requests.
 */
@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final PaymentTransactionService paymentTransactionService;
    private final RestAuthSessionService restAuthSessionService;

    public TransactionController(PaymentTransactionService paymentTransactionService,
                                 RestAuthSessionService restAuthSessionService) {
        this.paymentTransactionService = paymentTransactionService;
        this.restAuthSessionService = restAuthSessionService;
    }

    /**
     * Lists all payment transactions across every autopay owned by the authenticated user.
     */
    @GetMapping
    public ResponseEntity<List<PaymentTransactionResponse>> getAllTransactions(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.getAllTransactionsForUser(userId));
    }

    /**
     * Records a new payment transaction against one of the logged-in user's autopays.
     */
    @PostMapping
    public ResponseEntity<PaymentTransactionResponse> createTransaction(
            @Valid @RequestBody CreateTransactionRequest request,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        PaymentTransactionResponse created = paymentTransactionService.addTransactionDto(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Lists payment history for a single autopay belonging to the authenticated user.
     */
    @GetMapping("/autopay/{autopayId}")
    public ResponseEntity<List<PaymentTransactionResponse>> getTransactionsByAutopay(
            @PathVariable("autopayId") Long autopayId,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.getTransactionsByAutopayIdForUser(autopayId, userId));
    }

    /**
     * Returns one transaction by ID after verifying that the parent autopay belongs to the user.
     */
    @GetMapping("/{transactionId}")
    public ResponseEntity<PaymentTransactionResponse> getTransactionById(
            @PathVariable("transactionId") Long transactionId,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.getTransactionByIdForUser(transactionId, userId));
    }
}
