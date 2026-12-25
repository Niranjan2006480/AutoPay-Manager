package com.autopaymanager.service;

import com.autopaymanager.dto.request.CreateTransactionRequest;
import com.autopaymanager.dto.request.UpdateTransactionRequest;
import com.autopaymanager.dto.response.PageResponse;
import com.autopaymanager.dto.response.PaymentTransactionResponse;
import com.autopaymanager.dto.response.TransactionSummaryResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.PaymentTransaction;
import com.autopaymanager.entity.TransactionStatus;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.PaymentTransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service class for recording, editing, filtering, summarizing, and exporting
 * autopay payment transactions. All operations enforce user ownership.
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
        if (transaction.getCurrency() == null || transaction.getCurrency().isBlank()) {
            transaction.setCurrency(autopay.getCurrency() != null ? autopay.getCurrency() : "INR");
        } else {
            transaction.setCurrency(transaction.getCurrency().trim().toUpperCase());
        }
        if (transaction.getPaymentMethod() == null || transaction.getPaymentMethod().isBlank()) {
            transaction.setPaymentMethod(autopay.getPaymentMethod());
        } else {
            transaction.setPaymentMethod(transaction.getPaymentMethod().trim());
        }
        if (transaction.getManualEntry() == null) {
            transaction.setManualEntry(Boolean.TRUE);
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
        transaction.setCurrency(request.getCurrency());
        transaction.setPaymentMethod(request.getPaymentMethod());
        transaction.setDescription(request.getDescription() != null && !request.getDescription().isBlank()
                ? request.getDescription().trim() : null);
        transaction.setManualEntry(request.getManualEntry() != null ? request.getManualEntry() : Boolean.TRUE);

        PaymentTransaction saved = addTransaction(request.getAutopayId(), userId, transaction);
        return PaymentTransactionResponse.fromEntity(saved);
    }

    @Transactional
    public PaymentTransactionResponse updateTransactionDto(Long transactionId, UpdateTransactionRequest request, Long userId) {
        PaymentTransaction existing = getOwnedTransaction(transactionId, userId);

        existing.setAmount(request.getAmount());
        existing.setTransactionDate(request.getTransactionDate());
        existing.setTransactionStatus(request.getTransactionStatus());
        existing.setTransactionReference(request.getTransactionReference().trim());
        if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
            existing.setCurrency(request.getCurrency().trim().toUpperCase());
        }
        if (request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank()) {
            existing.setPaymentMethod(request.getPaymentMethod().trim());
        }
        existing.setDescription(request.getDescription() != null && !request.getDescription().isBlank()
                ? request.getDescription().trim() : null);

        PaymentTransaction saved = paymentTransactionRepository.save(existing);
        return PaymentTransactionResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentTransaction> getTransactionsByAutopayId(Long autopayId) {
        if (autopayId == null) {
            throw new IllegalArgumentException("Autopay ID cannot be null");
        }
        return paymentTransactionRepository.findByAutopayIdOrderByTransactionDateDesc(autopayId);
    }

    @Transactional(readOnly = true)
    public List<PaymentTransactionResponse> getAllTransactionsForUser(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        List<PaymentTransaction> transactions =
                paymentTransactionRepository.findByAutopayUserIdOrderByTransactionDateDescIdDesc(userId);
        return toResponseList(transactions);
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentTransactionResponse> searchTransactionsForUser(
            Long userId, Long autopayId, TransactionStatus status, String merchant,
            String query, LocalDate startDate, LocalDate endDate, int page, int size) {
        List<PaymentTransaction> filtered = filterTransactions(userId, autopayId, status, merchant, query, startDate, endDate);
        int safeSize = Math.max(1, Math.min(size, 200));
        int safePage = Math.max(0, page);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());
        return new PageResponse<>(toResponseList(filtered.subList(from, to)), safePage, safeSize, filtered.size());
    }

    @Transactional(readOnly = true)
    public TransactionSummaryResponse getTransactionSummaryForUser(Long userId, LocalDate startDate, LocalDate endDate) {
        List<PaymentTransaction> list = filterTransactions(userId, null, null, null, null, startDate, endDate);

        long successCount = 0;
        long failedCount = 0;
        long pendingCount = 0;
        long refundedCount = 0;
        BigDecimal successTotal = BigDecimal.ZERO;
        BigDecimal refundedTotal = BigDecimal.ZERO;
        Map<YearMonth, BigDecimal> monthTotals = new LinkedHashMap<>();
        Map<YearMonth, Long> monthCounts = new LinkedHashMap<>();

        for (PaymentTransaction tx : list) {
            TransactionStatus st = tx.getTransactionStatus();
            if (st == TransactionStatus.SUCCESSFUL) {
                successCount++;
                successTotal = successTotal.add(tx.getAmount());
                YearMonth ym = YearMonth.from(tx.getTransactionDate());
                monthTotals.put(ym, monthTotals.getOrDefault(ym, BigDecimal.ZERO).add(tx.getAmount()));
                monthCounts.put(ym, monthCounts.getOrDefault(ym, 0L) + 1L);
            } else if (st == TransactionStatus.FAILED) {
                failedCount++;
            } else if (st == TransactionStatus.PENDING) {
                pendingCount++;
            } else if (st == TransactionStatus.REFUNDED) {
                refundedCount++;
                refundedTotal = refundedTotal.add(tx.getAmount());
            }
        }

        List<YearMonth> sortedMonths = new ArrayList<>(monthTotals.keySet());
        sortedMonths.sort(Comparator.naturalOrder());
        List<TransactionSummaryResponse.MonthlyTotalItem> monthlyItems = new ArrayList<>();
        for (YearMonth ym : sortedMonths) {
            monthlyItems.add(new TransactionSummaryResponse.MonthlyTotalItem(
                    ym.toString(),
                    monthTotals.get(ym).setScale(2, RoundingMode.HALF_UP),
                    monthCounts.get(ym)
            ));
        }

        TransactionSummaryResponse summary = new TransactionSummaryResponse();
        summary.setTotalCount(list.size());
        summary.setSuccessfulCount(successCount);
        summary.setFailedCount(failedCount);
        summary.setPendingCount(pendingCount);
        summary.setRefundedCount(refundedCount);
        summary.setSuccessfulTotal(successTotal.setScale(2, RoundingMode.HALF_UP));
        summary.setRefundedTotal(refundedTotal.setScale(2, RoundingMode.HALF_UP));
        summary.setMonthlyBreakdown(monthlyItems);
        return summary;
    }

    /**
     * Generates a safe RFC 4180 CSV export with formula-injection protection.
     */
    @Transactional(readOnly = true)
    public String exportTransactionsCsv(Long userId, Long autopayId, TransactionStatus status,
                                        String merchant, String query, LocalDate startDate, LocalDate endDate) {
        List<PaymentTransaction> list = filterTransactions(userId, autopayId, status, merchant, query, startDate, endDate);
        StringBuilder sb = new StringBuilder();
        sb.append("Transaction ID,Subscription ID,Merchant,Amount,Currency,Transaction Date,Status,Payment Reference,Payment Method,Entry Source,Description\n");
        for (PaymentTransaction tx : list) {
            Autopay ap = tx.getAutopay();
            sb.append(csvCell(tx.getId())).append(',')
              .append(csvCell(ap != null ? ap.getId() : "")).append(',')
              .append(csvCell(ap != null ? ap.getMerchantName() : "")).append(',')
              .append(csvCell(tx.getAmount())).append(',')
              .append(csvCell(tx.getCurrency())).append(',')
              .append(csvCell(tx.getTransactionDate())).append(',')
              .append(csvCell(tx.getTransactionStatus())).append(',')
              .append(csvCell(tx.getTransactionReference())).append(',')
              .append(csvCell(tx.getPaymentMethod() != null ? tx.getPaymentMethod() : (ap != null ? ap.getPaymentMethod() : ""))).append(',')
              .append(csvCell(Boolean.TRUE.equals(tx.getManualEntry()) ? "MANUAL" : "RECORDED")).append(',')
              .append(csvCell(tx.getDescription() != null ? tx.getDescription() : ""))
              .append('\n');
        }
        return sb.toString();
    }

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

    @Transactional(readOnly = true)
    public PaymentTransactionResponse getTransactionByIdForUser(Long transactionId, Long userId) {
        return PaymentTransactionResponse.fromEntity(getOwnedTransaction(transactionId, userId));
    }

    private PaymentTransaction getOwnedTransaction(Long transactionId, Long userId) {
        if (transactionId == null || userId == null) {
            throw new IllegalArgumentException("Transaction ID and User ID cannot be null");
        }

        PaymentTransaction transaction = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found with id: " + transactionId));

        Autopay autopay = transaction.getAutopay();
        if (autopay == null || autopay.getUser() == null || !autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Transaction does not belong to user id: " + userId);
        }

        return transaction;
    }

    private List<PaymentTransaction> filterTransactions(Long userId, Long autopayId, TransactionStatus status,
                                                        String merchant, String query,
                                                        LocalDate startDate, LocalDate endDate) {
        List<PaymentTransaction> all =
                paymentTransactionRepository.findByAutopayUserIdOrderByTransactionDateDescIdDesc(userId);
        String m = merchant != null ? merchant.trim().toLowerCase() : "";
        String q = query != null ? query.trim().toLowerCase() : "";

        List<PaymentTransaction> out = new ArrayList<>();
        for (PaymentTransaction tx : all) {
            if (autopayId != null && (tx.getAutopay() == null || !autopayId.equals(tx.getAutopay().getId()))) {
                continue;
            }
            if (status != null && tx.getTransactionStatus() != status) {
                continue;
            }
            if (startDate != null && tx.getTransactionDate() != null && tx.getTransactionDate().isBefore(startDate)) {
                continue;
            }
            if (endDate != null && tx.getTransactionDate() != null && tx.getTransactionDate().isAfter(endDate)) {
                continue;
            }
            String merchantName = tx.getAutopay() != null && tx.getAutopay().getMerchantName() != null
                    ? tx.getAutopay().getMerchantName().toLowerCase() : "";
            if (!m.isEmpty() && !merchantName.contains(m)) {
                continue;
            }
            if (!q.isEmpty()) {
                String ref = tx.getTransactionReference() != null ? tx.getTransactionReference().toLowerCase() : "";
                String desc = tx.getDescription() != null ? tx.getDescription().toLowerCase() : "";
                if (!merchantName.contains(q) && !ref.contains(q) && !desc.contains(q)) {
                    continue;
                }
            }
            out.add(tx);
        }
        return out;
    }

    private String csvCell(Object value) {
        String s = value == null ? "" : String.valueOf(value);
        // Prevent CSV formula injection in spreadsheet tools
        if (!s.isEmpty() && (s.startsWith("=") || s.startsWith("+") || s.startsWith("-") || s.startsWith("@"))) {
            s = "'" + s;
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private List<PaymentTransactionResponse> toResponseList(List<PaymentTransaction> transactions) {
        List<PaymentTransactionResponse> responses = new ArrayList<>();
        for (PaymentTransaction transaction : transactions) {
            responses.add(PaymentTransactionResponse.fromEntity(transaction));
        }
        return responses;
    }
}
