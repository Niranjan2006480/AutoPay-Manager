package com.autopaymanager.service;

import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.dto.response.CalendarEventResponse;
import com.autopaymanager.dto.response.DashboardAnalyticsResponse;
import com.autopaymanager.dto.response.PaymentTransactionResponse;
import com.autopaymanager.dto.response.ReminderResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.FreeTrial;
import com.autopaymanager.entity.PaymentTransaction;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import com.autopaymanager.entity.TransactionStatus;
import com.autopaymanager.entity.TrialStatus;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.FreeTrialRepository;
import com.autopaymanager.repository.PaymentTransactionRepository;
import com.autopaymanager.repository.ReminderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes real dashboard KPIs, spending charts, and payment calendar events
 * strictly from the logged-in user's database records.
 */
@Service
public class AnalyticsService {

    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yy");

    private final AutopayRepository autopayRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final ReminderRepository reminderRepository;
    private final FreeTrialRepository freeTrialRepository;
    private final BillingCalculationService billingCalculationService;
    private final NotificationService notificationService;
    private final AutopayService autopayService;

    public AnalyticsService(AutopayRepository autopayRepository,
                            PaymentTransactionRepository transactionRepository,
                            ReminderRepository reminderRepository,
                            FreeTrialRepository freeTrialRepository,
                            BillingCalculationService billingCalculationService,
                            NotificationService notificationService,
                            AutopayService autopayService) {
        this.autopayRepository = autopayRepository;
        this.transactionRepository = transactionRepository;
        this.reminderRepository = reminderRepository;
        this.freeTrialRepository = freeTrialRepository;
        this.billingCalculationService = billingCalculationService;
        this.notificationService = notificationService;
        this.autopayService = autopayService;
    }

    @Transactional(readOnly = true)
    public DashboardAnalyticsResponse getDashboardAnalytics(Long userId) {
        LocalDate today = LocalDate.now();
        List<Autopay> allAutopays = autopayRepository.findByUserId(userId);
        List<PaymentTransaction> allTransactions =
                transactionRepository.findByAutopayUserIdOrderByTransactionDateDescIdDesc(userId);
        List<Reminder> allReminders = reminderRepository.findByAutopayUserIdOrderByReminderDateAsc(userId);
        List<FreeTrial> allTrials = freeTrialRepository.findByUserIdOrderByTrialExpiryDateAscIdDesc(userId);

        int activeCount = 0;
        int pausedCount = 0;
        int cancelledCount = 0;
        List<Autopay> activeList = new ArrayList<>();
        List<AutopayResponse> upcoming = new ArrayList<>();
        List<AutopayResponse> overdue = new ArrayList<>();

        Map<String, List<Autopay>> byCategory = new LinkedHashMap<>();
        Map<BillingCycle, List<Autopay>> byCycle = new LinkedHashMap<>();

        for (Autopay ap : allAutopays) {
            if (ap.getStatus() == AutopayStatus.ACTIVE) {
                activeCount++;
                activeList.add(ap);
                if (billingCalculationService.isOverdue(ap, today)) {
                    overdue.add(autopayService.toEnrichedDto(ap));
                } else {
                    upcoming.add(autopayService.toEnrichedDto(ap));
                }
                String cat = (ap.getCategory() != null && !ap.getCategory().isBlank()) ? ap.getCategory() : "Other";
                byCategory.computeIfAbsent(cat, k -> new ArrayList<>()).add(ap);
                byCycle.computeIfAbsent(ap.getBillingCycle(), k -> new ArrayList<>()).add(ap);
            } else if (ap.getStatus() == AutopayStatus.PAUSED) {
                pausedCount++;
            } else if (ap.getStatus() == AutopayStatus.CANCELLED) {
                cancelledCount++;
            }
        }

        upcoming.sort(Comparator.comparing(AutopayResponse::getNextPaymentDate));
        overdue.sort(Comparator.comparing(AutopayResponse::getNextPaymentDate));

        int activeTrials = 0;
        int expiringTrials = 0;
        for (FreeTrial t : allTrials) {
            if (t.getStatus() == TrialStatus.ACTIVE) {
                activeTrials++;
                if (t.getTrialExpiryDate() != null && !t.getTrialExpiryDate().isAfter(today.plusDays(7))) {
                    expiringTrials++;
                }
            }
        }

        long pendingRemindersCount = 0;
        List<ReminderResponse> upcomingReminders = new ArrayList<>();
        for (Reminder r : allReminders) {
            if (r.getReminderStatus() == ReminderStatus.PENDING || r.getReminderStatus() == ReminderStatus.SNOOZED) {
                pendingRemindersCount++;
                if (upcomingReminders.size() < 6) {
                    upcomingReminders.add(ReminderResponse.fromEntity(r));
                }
            }
        }

        List<PaymentTransactionResponse> recentTx = new ArrayList<>();
        for (int i = 0; i < Math.min(6, allTransactions.size()); i++) {
            recentTx.add(PaymentTransactionResponse.fromEntity(allTransactions.get(i)));
        }

        // Chart 1: Monthly spending trend over last 6 months (real SUCCESSFUL transactions only)
        YearMonth currentYm = YearMonth.from(today);
        Map<YearMonth, BigDecimal> trendTotals = new LinkedHashMap<>();
        Map<YearMonth, Long> trendCounts = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = currentYm.minusMonths(i);
            trendTotals.put(ym, BigDecimal.ZERO);
            trendCounts.put(ym, 0L);
        }
        for (PaymentTransaction tx : allTransactions) {
            if (tx.getTransactionStatus() == TransactionStatus.SUCCESSFUL && tx.getTransactionDate() != null) {
                YearMonth ym = YearMonth.from(tx.getTransactionDate());
                if (trendTotals.containsKey(ym)) {
                    trendTotals.put(ym, trendTotals.get(ym).add(tx.getAmount()));
                    trendCounts.put(ym, trendCounts.get(ym) + 1L);
                }
            }
        }
        List<DashboardAnalyticsResponse.ChartPoint> trendPoints = new ArrayList<>();
        for (Map.Entry<YearMonth, BigDecimal> e : trendTotals.entrySet()) {
            trendPoints.add(new DashboardAnalyticsResponse.ChartPoint(
                    e.getKey().format(MONTH_LABEL),
                    e.getValue().setScale(2, RoundingMode.HALF_UP),
                    trendCounts.get(e.getKey())
            ));
        }

        // Chart 2: Category-wise expenditure (active subscriptions)
        List<DashboardAnalyticsResponse.CategorySpend> categories = new ArrayList<>();
        for (Map.Entry<String, List<Autopay>> e : byCategory.entrySet()) {
            BigDecimal mTotal = billingCalculationService.calculateTotalMonthlyRecurring(e.getValue());
            BigDecimal yTotal = billingCalculationService.calculateTotalYearlyProjected(e.getValue());
            categories.add(new DashboardAnalyticsResponse.CategorySpend(e.getKey(), e.getValue().size(), mTotal, yTotal));
        }
        categories.sort((a, b) -> b.getMonthlyAmount().compareTo(a.getMonthlyAmount()));

        // Chart 3: Status distribution
        List<DashboardAnalyticsResponse.StatusSlice> statusDistribution = List.of(
                new DashboardAnalyticsResponse.StatusSlice("ACTIVE", activeCount),
                new DashboardAnalyticsResponse.StatusSlice("PAUSED", pausedCount),
                new DashboardAnalyticsResponse.StatusSlice("CANCELLED", cancelledCount)
        );

        // Chart 4: Monthly vs Yearly spending by billing cycle
        List<DashboardAnalyticsResponse.CycleComparison> monthlyVsYearly = new ArrayList<>();
        for (BillingCycle cycle : BillingCycle.values()) {
            List<Autopay> items = byCycle.get(cycle);
            if (items == null || items.isEmpty()) {
                continue;
            }
            monthlyVsYearly.add(new DashboardAnalyticsResponse.CycleComparison(
                    cycle.name(),
                    items.size(),
                    billingCalculationService.calculateTotalMonthlyRecurring(items),
                    billingCalculationService.calculateTotalYearlyProjected(items)
            ));
        }

        DashboardAnalyticsResponse res = new DashboardAnalyticsResponse();
        res.setTotalSubscriptions(allAutopays.size());
        res.setActiveSubscriptions(activeCount);
        res.setPausedSubscriptions(pausedCount);
        res.setCancelledSubscriptions(cancelledCount);
        res.setOverdueSubscriptionsCount(overdue.size());
        res.setActiveTrialsCount(activeTrials);
        res.setExpiringTrialsCount(expiringTrials);
        res.setPendingRemindersCount(pendingRemindersCount);
        res.setUnreadNotificationsCount(notificationService.getUnreadCount(userId));
        res.setMonthlyRecurringTotal(billingCalculationService.calculateTotalMonthlyRecurring(activeList));
        res.setYearlyProjectedTotal(billingCalculationService.calculateTotalYearlyProjected(activeList));
        res.setUpcomingPayments(upcoming);
        res.setOverduePayments(overdue);
        res.setUpcomingReminders(upcomingReminders);
        res.setRecentTransactions(recentTx);
        res.setMonthlySpendingTrend(trendPoints);
        res.setCategoryBreakdown(categories);
        res.setStatusDistribution(statusDistribution);
        res.setMonthlyVsYearly(monthlyVsYearly);
        return res;
    }

    @Transactional(readOnly = true)
    public List<CalendarEventResponse> getCalendarEvents(Long userId, int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<CalendarEventResponse> events = new ArrayList<>();

        List<Autopay> autopays = autopayRepository.findByUserId(userId);
        for (Autopay ap : autopays) {
            if (ap.getStatus() == AutopayStatus.CANCELLED || ap.getNextPaymentDate() == null) {
                continue;
            }
            // Project occurrences inside the requested month safely for ACTIVE/PAUSED mandates
            LocalDate occurrence = ap.getNextPaymentDate();
            if (!occurrence.isBefore(start) && !occurrence.isAfter(end)) {
                events.add(new CalendarEventResponse(
                        "pay-" + ap.getId() + "-" + occurrence,
                        "PAYMENT",
                        occurrence,
                        ap.getMerchantName(),
                        ap.getBillingCycle().name() + " • " + ap.getPaymentMethod(),
                        ap.getStatus().name(),
                        ap.getAmount(),
                        ap.getCurrency(),
                        ap.getId(),
                        null,
                        null
                ));
            } else if (ap.getStatus() == AutopayStatus.ACTIVE && occurrence.isBefore(end)) {
                LocalDate cursor = occurrence;
                int guard = 0;
                while (cursor.isBefore(start) && guard < 120) {
                    cursor = billingCalculationService.calculateNextBillingDate(
                            cursor, ap.getBillingCycle(), ap.getCustomIntervalDays());
                    guard++;
                }
                while (!cursor.isAfter(end) && guard < 150) {
                    events.add(new CalendarEventResponse(
                            "pay-proj-" + ap.getId() + "-" + cursor,
                            "PAYMENT",
                            cursor,
                            ap.getMerchantName(),
                            "Projected • " + ap.getBillingCycle().name(),
                            "PROJECTED",
                            ap.getAmount(),
                            ap.getCurrency(),
                            ap.getId(),
                            null,
                            null
                    ));
                    cursor = billingCalculationService.calculateNextBillingDate(
                            cursor, ap.getBillingCycle(), ap.getCustomIntervalDays());
                    guard++;
                }
            }
        }

        List<Reminder> reminders = reminderRepository.findByAutopayUserIdOrderByReminderDateAsc(userId);
        for (Reminder r : reminders) {
            if (r.getReminderDate() == null || r.getReminderDate().isBefore(start) || r.getReminderDate().isAfter(end)) {
                continue;
            }
            if (r.getReminderStatus() == ReminderStatus.CANCELLED || r.getReminderStatus() == ReminderStatus.DISMISSED) {
                continue;
            }
            Autopay ap = r.getAutopay();
            events.add(new CalendarEventResponse(
                    "rem-" + r.getId(),
                    "REMINDER",
                    r.getReminderDate(),
                    (ap != null ? ap.getMerchantName() : "Subscription") + " Reminder",
                    r.getDaysBefore() == 0 ? "Payment day alert" : r.getDaysBefore() + " day(s) before",
                    r.getReminderStatus().name(),
                    ap != null ? ap.getAmount() : null,
                    ap != null ? ap.getCurrency() : "INR",
                    ap != null ? ap.getId() : null,
                    null,
                    r.getId()
            ));
        }

        List<FreeTrial> trials = freeTrialRepository.findByUserIdOrderByTrialExpiryDateAscIdDesc(userId);
        for (FreeTrial t : trials) {
            if (t.getTrialExpiryDate() == null || t.getTrialExpiryDate().isBefore(start) || t.getTrialExpiryDate().isAfter(end)) {
                continue;
            }
            if (t.getStatus() == TrialStatus.CANCELLED) {
                continue;
            }
            events.add(new CalendarEventResponse(
                    "trial-" + t.getId(),
                    "TRIAL_EXPIRY",
                    t.getTrialExpiryDate(),
                    t.getMerchantName() + " Trial Ends",
                    "First charge: " + t.getCurrency() + " " + t.getFirstPaidAmount(),
                    t.getStatus().name(),
                    t.getFirstPaidAmount(),
                    t.getCurrency(),
                    t.getConvertedAutopay() != null ? t.getConvertedAutopay().getId() : null,
                    t.getId(),
                    null
            ));
        }

        events.sort(Comparator.comparing(CalendarEventResponse::getDate).thenComparing(CalendarEventResponse::getEventType));
        return events;
    }
}
