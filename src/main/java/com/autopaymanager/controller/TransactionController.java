package com.autopaymanager.controller;

import com.autopaymanager.dto.response.PaymentTransactionResponse;
import com.autopaymanager.service.PaymentTransactionService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for reading payment transaction history owned by the authenticated user.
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

    @GetMapping("/autopay/{autopayId}")
    public ResponseEntity<List<PaymentTransactionResponse>> getTransactionsByAutopay(
            @PathVariable("autopayId") Long autopayId,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.getTransactionsByAutopayIdForUser(autopayId, userId));
    }

    @GetMapping("/{transactionId}")
    public ResponseEntity<PaymentTransactionResponse> getTransactionById(
            @PathVariable("transactionId") Long transactionId,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.getTransactionByIdForUser(transactionId, userId));
    }
}
