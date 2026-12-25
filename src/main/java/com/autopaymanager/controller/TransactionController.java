package com.autopaymanager.controller;

import com.autopaymanager.dto.request.CreateTransactionRequest;
import com.autopaymanager.dto.request.UpdateTransactionRequest;
import com.autopaymanager.dto.response.PageResponse;
import com.autopaymanager.dto.response.PaymentTransactionResponse;
import com.autopaymanager.dto.response.TransactionSummaryResponse;
import com.autopaymanager.entity.TransactionStatus;
import com.autopaymanager.service.PaymentTransactionService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for viewing, recording, editing, filtering, summarizing,
 * and exporting payment history for the logged-in user.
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

    @GetMapping
    public ResponseEntity<List<PaymentTransactionResponse>> getAllTransactions(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.getAllTransactionsForUser(userId));
    }

    @GetMapping("/search")
    public ResponseEntity<PageResponse<PaymentTransactionResponse>> searchTransactions(
            @RequestParam(required = false) Long autopayId,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) String merchant,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.searchTransactionsForUser(
                userId, autopayId, status, merchant, q, startDate, endDate, page, size));
    }

    @GetMapping("/summary")
    public ResponseEntity<TransactionSummaryResponse> getSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.getTransactionSummaryForUser(userId, startDate, endDate));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) Long autopayId,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) String merchant,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        String csv = paymentTransactionService.exportTransactionsCsv(
                userId, autopayId, status, merchant, q, startDate, endDate);
        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"autopay-transactions.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(bytes);
    }

    @PostMapping
    public ResponseEntity<PaymentTransactionResponse> createTransaction(
            @Valid @RequestBody CreateTransactionRequest request,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        PaymentTransactionResponse created = paymentTransactionService.addTransactionDto(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{transactionId}")
    public ResponseEntity<PaymentTransactionResponse> updateTransaction(
            @PathVariable("transactionId") Long transactionId,
            @Valid @RequestBody UpdateTransactionRequest request,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(paymentTransactionService.updateTransactionDto(transactionId, request, userId));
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
