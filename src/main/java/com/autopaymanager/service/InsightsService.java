package com.autopaymanager.service;

import com.autopaymanager.dto.response.InsightResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.FreeTrial;
import com.autopaymanager.entity.PaymentTransaction;
import com.autopaymanager.entity.SubscriptionPriceHistory;
import com.autopaymanager.entity.TrialStatus;
import com.autopaymanager.entity.UserPreference;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.FreeTrialRepository;
import com.autopaymanager.repository.PaymentTransactionRepository;
import com.autopaymanager.repository.SubscriptionPriceHistoryRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates strictly rule-based subscription insights grounded in actual database records.
 * Uses cautious phrasing ("Possible duplicate") when evidence is heuristic.
 */
@Service
public class InsightsService {

    private final AutopayRepository autopayRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final SubscriptionPriceHistoryRepository priceHistoryRepository;
    private final FreeTrialRepository freeTrialRepository;
    private final BillingCalculationService billingCalculationService;
    private final UserPreferenceService userPreferenceService;

    public InsightsService(AutopayRepository autopayRepository,
                           PaymentTransactionRepository transactionRepository,
                           SubscriptionPriceHistoryRepository priceHistoryRepository,
                           FreeTrialRepository freeTrialRepository,
                           BillingCalculationService billingCalculationService,
                           UserPreferenceService userPreferenceService) {
        this.autopayRepository = autopayRepository;
        this.transactionRepository = transactionRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.freeTrialRepository = freeTrialRepository;
        this.billingCalculationService = billingCalculationService;
        this.userPreferenceService = userPreferenceService;
    }

    @Transactional
    public List<InsightResponse> generateInsights(Long userId) {
        List<InsightResponse> insights = new ArrayList<>();
        LocalDate today = LocalDate.now();
        UserPreference pref = userPreferenceService.getOrCreatePreference(userId);
        List<Autopay> allAutopays = autopayRepository.findByUserId(userId);
        List<Autopay> active = allAutopays.stream().filter(a -> a.getStatus() == AutopayStatus.ACTIVE).toList();
        List<PaymentTransaction> transactions =
                transactionRepository.findByAutopayUserIdOrderByTransactionDateDescIdDesc(userId);
        List<SubscriptionPriceHistory> priceChanges =
                priceHistoryRepository.findByUserIdOrderByChangedAtDescIdDesc(userId);
        List<FreeTrial> trials = freeTrialRepository.findByUserIdOrderByTrialExpiryDateAscIdDesc(userId);

        // 1. High recurring expenditure vs user threshold
        BigDecimal monthlyTotal = billingCalculationService.calculateTotalMonthlyRecurring(active);
        if (monthlyTotal.compareTo(pref.getHighSpendThreshold()) > 0) {
            insights.add(new InsightResponse(
                    "high-spend",
                    "HIGH_EXPENDITURE",
                    "ALERT",
                    "Monthly recurring spend exceeds your threshold",
                    "Active recurring commitments total " + pref.getDefaultCurrency() + " " + monthlyTotal
                            + "/month, above your configured threshold of "
                            + pref.getDefaultCurrency() + " " + pref.getHighSpendThreshold() + ".",
                    "Review your highest-cost subscriptions or pause services you are not actively using.",
                    null,
                    null,
                    monthlyTotal.subtract(pref.getHighSpendThreshold())
            ));
        }

        // 2. Possible duplicate subscriptions (same normalized merchant name or same category+amount+cycle)
        Set<String> reportedPairs = new HashSet<>();
        for (int i = 0; i < active.size(); i++) {
            for (int j = i + 1; j < active.size(); j++) {
                Autopay a = active.get(i);
                Autopay b = active.get(j);
                String normA = normalizeMerchant(a.getMerchantName());
                String normB = normalizeMerchant(b.getMerchantName());
                boolean sameName = !normA.isEmpty() && (normA.equals(normB) || normA.contains(normB) || normB.contains(normA));
                boolean sameSignature = a.getAmount().compareTo(b.getAmount()) == 0
                        && a.getBillingCycle() == b.getBillingCycle()
                        && a.getCategory() != null && a.getCategory().equalsIgnoreCase(b.getCategory());
                String key = Math.min(a.getId(), b.getId()) + "-" + Math.max(a.getId(), b.getId());
                if ((sameName || sameSignature) && reportedPairs.add(key)) {
                    insights.add(new InsightResponse(
                            "dup-" + key,
                            "POSSIBLE_DUPLICATE",
                            "WARNING",
                            "Possible duplicate: " + a.getMerchantName() + " & " + b.getMerchantName(),
                            "Both active subscriptions share similar "
                                    + (sameName ? "merchant names" : "category, amount, and billing cycle")
                                    + " (" + a.getCurrency() + " " + a.getAmount() + " / " + a.getBillingCycle() + ").",
                            "Verify whether both mandates are intentional (for example, family vs personal plans).",
                            a.getId(),
                            null,
                            billingCalculationService.calculateYearlyProjected(b.getAmount(), b.getBillingCycle(), b.getCustomIntervalDays())
                    ));
                }
            }
        }

        // 3. Active subscriptions with no recent transaction records (last 90 days)
        LocalDate ninetyDaysAgo = today.minusDays(90);
        Map<Long, LocalDate> latestTxByAutopay = new HashMap<>();
        for (PaymentTransaction tx : transactions) {
            if (tx.getAutopay() == null || tx.getTransactionDate() == null) continue;
            Long apId = tx.getAutopay().getId();
            LocalDate existing = latestTxByAutopay.get(apId);
            if (existing == null || tx.getTransactionDate().isAfter(existing)) {
                latestTxByAutopay.put(apId, tx.getTransactionDate());
            }
        }
        for (Autopay ap : active) {
            LocalDate lastTx = latestTxByAutopay.get(ap.getId());
            boolean oldRecord = ap.getCreatedAt() != null && ap.getCreatedAt().toLocalDate().isBefore(today.minusDays(30));
            if (lastTx == null && (oldRecord || (ap.getNextPaymentDate() != null && ap.getNextPaymentDate().isBefore(today)))) {
                insights.add(new InsightResponse(
                        "no-tx-" + ap.getId(),
                        "NO_RECENT_TRANSACTIONS",
                        "INFO",
                        "No transaction records for " + ap.getMerchantName(),
                        "This active subscription has no recorded transactions yet.",
                        "Log manual payments in Transaction History to track actual debits accurately.",
                        ap.getId(),
                        null,
                        ap.getAmount()
                ));
            } else if (lastTx != null && lastTx.isBefore(ninetyDaysAgo) && ap.getBillingCycle() != BillingCycle.YEARLY
                    && ap.getBillingCycle() != BillingCycle.HALF_YEARLY) {
                insights.add(new InsightResponse(
                        "stale-tx-" + ap.getId(),
                        "NO_RECENT_TRANSACTIONS",
                        "INFO",
                        "No recent payments logged for " + ap.getMerchantName(),
                        "The last recorded transaction was on " + lastTx + " (over 90 days ago).",
                        "Confirm whether this subscription is still active or pause it in AutoPay-Manager.",
                        ap.getId(),
                        null,
                        ap.getAmount()
                ));
            }
        }

        // 4. Upcoming annual renewals within 45 days
        LocalDate fortyFiveDays = today.plusDays(45);
        for (Autopay ap : active) {
            if (ap.getBillingCycle() == BillingCycle.YEARLY
                    && ap.getNextPaymentDate() != null
                    && !ap.getNextPaymentDate().isBefore(today)
                    && !ap.getNextPaymentDate().isAfter(fortyFiveDays)) {
                insights.add(new InsightResponse(
                        "annual-" + ap.getId(),
                        "UPCOMING_ANNUAL_RENEWAL",
                        "WARNING",
                        "Upcoming annual renewal: " + ap.getMerchantName(),
                        ap.getMerchantName() + " renews for " + ap.getCurrency() + " " + ap.getAmount()
                                + " on " + ap.getNextPaymentDate() + ".",
                        "Check your payment method balance or cancel directly with the merchant before renewal if no longer needed.",
                        ap.getId(),
                        null,
                        ap.getAmount()
                ));
            }
        }

        // 5. Recent price increases
        for (SubscriptionPriceHistory ph : priceChanges) {
            if (ph.getNewAmount().compareTo(ph.getPreviousAmount()) > 0 && ph.getAutopay() != null) {
                Autopay ap = ph.getAutopay();
                BigDecimal diff = ph.getNewAmount().subtract(ph.getPreviousAmount());
                BigDecimal pct = ph.getPreviousAmount().compareTo(BigDecimal.ZERO) > 0
                        ? diff.multiply(BigDecimal.valueOf(100)).divide(ph.getPreviousAmount(), 1, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                BigDecimal annualImpact = billingCalculationService.calculateYearlyProjected(
                                ph.getNewAmount(), ap.getBillingCycle(), ap.getCustomIntervalDays())
                        .subtract(billingCalculationService.calculateYearlyProjected(
                                ph.getPreviousAmount(), ap.getBillingCycle(), ap.getCustomIntervalDays()));
                insights.add(new InsightResponse(
                        "price-" + ph.getId(),
                        "PRICE_INCREASE",
                        "WARNING",
                        "Price increase recorded: " + ap.getMerchantName(),
                        "Amount rose from " + ph.getCurrency() + " " + ph.getPreviousAmount()
                                + " to " + ph.getCurrency() + " " + ph.getNewAmount()
                                + " (+" + pct + "%, est. +" + ph.getCurrency() + " " + annualImpact + "/year).",
                        "Compare alternative plans or review usage value before the next billing cycle.",
                        ap.getId(),
                        null,
                        annualImpact
                ));
            }
        }

        // 6. High category-wise spending share (>= 40% when user has >= 2 active subscriptions)
        if (active.size() >= 2 && monthlyTotal.compareTo(BigDecimal.ZERO) > 0) {
            Map<String, List<Autopay>> byCat = new HashMap<>();
            for (Autopay ap : active) {
                String cat = (ap.getCategory() != null && !ap.getCategory().isBlank()) ? ap.getCategory() : "Other";
                byCat.computeIfAbsent(cat, k -> new ArrayList<>()).add(ap);
            }
            for (Map.Entry<String, List<Autopay>> e : byCat.entrySet()) {
                BigDecimal catMonthly = billingCalculationService.calculateTotalMonthlyRecurring(e.getValue());
                BigDecimal share = catMonthly.multiply(BigDecimal.valueOf(100))
                        .divide(monthlyTotal, 1, RoundingMode.HALF_UP);
                if (share.compareTo(BigDecimal.valueOf(40)) >= 0) {
                    insights.add(new InsightResponse(
                            "cat-" + e.getKey().toLowerCase(Locale.ROOT),
                            "HIGH_CATEGORY_SPEND",
                            "INFO",
                            "High spending share in " + e.getKey(),
                            e.getKey() + " accounts for " + share + "% (" + pref.getDefaultCurrency()
                                    + " " + catMonthly + "/month) of your active recurring spend.",
                            "Audit the " + e.getValue().size() + " subscription(s) in " + e.getKey() + " for potential consolidation.",
                            null,
                            null,
                            catMonthly
                    ));
                }
            }
        }

        // 7. Expiring free trials within 7 days
        for (FreeTrial t : trials) {
            if (t.getStatus() == TrialStatus.ACTIVE
                    && t.getTrialExpiryDate() != null
                    && !t.getTrialExpiryDate().isAfter(today.plusDays(7))) {
                insights.add(new InsightResponse(
                        "trial-exp-" + t.getId(),
                        "EXPIRING_TRIAL",
                        "ALERT",
                        "Free trial ending soon: " + t.getMerchantName(),
                        "Trial ends on " + t.getTrialExpiryDate() + " with a first paid charge of "
                                + t.getCurrency() + " " + t.getFirstPaidAmount() + ".",
                        "Cancel directly with the merchant before expiry if you do not want to be billed, or convert it to a tracked subscription.",
                        null,
                        t.getId(),
                        t.getFirstPaidAmount()
                ));
            }
        }

        return insights;
    }

    private String normalizeMerchant(String name) {
        if (name == null) {
            return "";
        }
        return name.toLowerCase(Locale.ROOT)
                .replaceAll("\\b(india|plus|pro|premium|ultra|basic|standard|family|plan|subscription|monthly|yearly|4k)\\b", "")
                .replaceAll("[^a-z0-9]", "");
    }
}
