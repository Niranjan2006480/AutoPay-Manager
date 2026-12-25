package com.autopaymanager.service;

import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.dto.response.AutopaySummaryResponse;
import com.autopaymanager.dto.response.PageResponse;
import com.autopaymanager.dto.response.ReminderResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.NotificationType;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.User;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service class handling all business logic for recurring autopay mandates:
 * creation, updates, pause/resume/cancel lifecycle, search/filter/sort,
 * centralized billing projections, price-change tracking, and dashboard summary.
 */
@Service
public class AutopayService {

    private final AutopayRepository autopayRepository;
    private final UserRepository userRepository;
    private final ReminderService reminderService;
    private final BillingCalculationService billingCalculationService;
    private final PriceHistoryService priceHistoryService;
    private final NotificationService notificationService;

    public AutopayService(AutopayRepository autopayRepository,
                          UserRepository userRepository,
                          ReminderService reminderService,
                          BillingCalculationService billingCalculationService,
                          PriceHistoryService priceHistoryService,
                          NotificationService notificationService) {
        this.autopayRepository = autopayRepository;
        this.userRepository = userRepository;
        this.reminderService = reminderService;
        this.billingCalculationService = billingCalculationService;
        this.priceHistoryService = priceHistoryService;
        this.notificationService = notificationService;
    }

    /**
     * Adds a new autopay for the given user, saves it in MySQL,
     * and generates reminders according to user preferences (default: 7, 1, 0 days before) if ACTIVE.
     */
    @Transactional
    public Autopay addAutopay(Long userId, Autopay autopay) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        if (autopay == null) {
            throw new IllegalArgumentException("Autopay data cannot be null");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        validateNewAutopayFields(autopay);

        if (autopay.getStatus() == null) {
            autopay.setStatus(AutopayStatus.ACTIVE);
        }
        if (autopay.getCategory() == null || autopay.getCategory().isBlank()) {
            autopay.setCategory("Other");
        } else {
            autopay.setCategory(autopay.getCategory().trim());
        }
        if (autopay.getCurrency() == null || autopay.getCurrency().isBlank()) {
            autopay.setCurrency("INR");
        } else {
            autopay.setCurrency(autopay.getCurrency().trim().toUpperCase());
        }
        if (autopay.getStartDate() == null) {
            autopay.setStartDate(autopay.getNextPaymentDate());
        }

        autopay.setUser(user);
        Autopay savedAutopay = autopayRepository.save(autopay);

        if (savedAutopay.getStatus() == AutopayStatus.ACTIVE) {
            reminderService.createDefaultReminders(savedAutopay);
        }

        return savedAutopay;
    }

    @Transactional(readOnly = true)
    public List<Autopay> getAutopaysByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return autopayRepository.findByUserId(userId);
    }

    @Transactional(readOnly = true)
    public List<Autopay> getActiveAutopaysByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return autopayRepository.findByUserIdAndStatus(userId, AutopayStatus.ACTIVE);
    }

    @Transactional(readOnly = true)
    public Autopay getAutopayById(Long autopayId, Long userId) {
        if (autopayId == null || userId == null) {
            throw new IllegalArgumentException("Autopay ID and User ID cannot be null");
        }

        Autopay autopay = autopayRepository.findById(autopayId)
                .orElseThrow(() -> new ResourceNotFoundException("Autopay not found with id: " + autopayId));

        if (!autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Autopay does not belong to user id: " + userId);
        }

        return autopay;
    }

    @Transactional
    public Autopay updateAutopay(Long autopayId, Long userId, Autopay updatedData) {
        return updateAutopay(autopayId, userId, updatedData, null, "MANUAL_UPDATE");
    }

    @Transactional
    public Autopay updateAutopay(Long autopayId, Long userId, Autopay updatedData,
                                 LocalDate priceEffectiveDate, String changeSource) {
        if (updatedData == null) {
            throw new IllegalArgumentException("Updated autopay data cannot be null");
        }

        Autopay existing = getAutopayById(autopayId, userId);
        LocalDate oldNextPaymentDate = existing.getNextPaymentDate();
        AutopayStatus oldStatus = existing.getStatus();
        BigDecimal oldAmount = existing.getAmount();

        if (oldStatus == AutopayStatus.CANCELLED) {
            throw new IllegalStateException("Cannot update or reactivate a CANCELLED autopay");
        }

        applyStatusTransition(existing, oldStatus, updatedData.getStatus());
        applyUpdatedFields(existing, updatedData);

        if (existing.getBillingCycle() == BillingCycle.CUSTOM) {
            billingCalculationService.validateCustomInterval(existing.getCustomIntervalDays());
        } else {
            existing.setCustomIntervalDays(null);
        }

        Autopay saved = autopayRepository.save(existing);

        // Automatically record real price history whenever amount changes
        if (oldAmount != null && saved.getAmount() != null && oldAmount.compareTo(saved.getAmount()) != 0) {
            priceHistoryService.recordPriceChange(saved, oldAmount, saved.getAmount(),
                    priceEffectiveDate != null ? priceEffectiveDate : LocalDate.now(),
                    changeSource != null && !changeSource.isBlank() ? changeSource : "MANUAL_UPDATE");

            String direction = saved.getAmount().compareTo(oldAmount) > 0 ? "increased" : "decreased";
            notificationService.createIdempotent(
                    saved.getUser(),
                    saved,
                    null,
                    null,
                    NotificationType.PRICE_CHANGE,
                    saved.getMerchantName() + " price " + direction,
                    saved.getMerchantName() + " changed from " + saved.getCurrency() + " " + oldAmount
                            + " to " + saved.getCurrency() + " " + saved.getAmount() + ".",
                    saved.getNextPaymentDate(),
                    saved.getAmount(),
                    saved.getCurrency(),
                    "price-change:" + saved.getId() + ":" + oldAmount + ":" + saved.getAmount() + ":" + LocalDate.now()
            );
        }

        syncRemindersAfterUpdate(saved, oldStatus, oldNextPaymentDate);
        return saved;
    }

    /**
     * Explicitly advances an ACTIVE subscription's next billing date by one cycle
     * (optionally catching up past skipped cycles).
     */
    @Transactional
    public AutopayResponse advanceCycleDto(Long autopayId, Long userId, boolean skipPastCycles) {
        Autopay autopay = getAutopayById(autopayId, userId);
        LocalDate nextDate = billingCalculationService.advanceOneCycle(autopay, skipPastCycles, LocalDate.now());
        autopay.setNextPaymentDate(nextDate);
        Autopay saved = autopayRepository.save(autopay);
        reminderService.cancelPendingReminders(saved.getId());
        reminderService.createDefaultReminders(saved);
        return toEnrichedDto(saved);
    }

    @Transactional
    public Autopay pauseAutopay(Long autopayId, Long userId) {
        Autopay autopay = getAutopayById(autopayId, userId);

        if (autopay.getStatus() != AutopayStatus.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE autopays can be paused. Current status: " + autopay.getStatus());
        }

        autopay.setStatus(AutopayStatus.PAUSED);
        Autopay saved = autopayRepository.save(autopay);

        reminderService.cancelPendingReminders(autopayId);
        return saved;
    }

    @Transactional
    public Autopay resumeAutopay(Long autopayId, Long userId) {
        Autopay autopay = getAutopayById(autopayId, userId);

        if (autopay.getStatus() != AutopayStatus.PAUSED) {
            throw new IllegalStateException("Only PAUSED autopays can be resumed. Current status: " + autopay.getStatus());
        }

        autopay.setStatus(AutopayStatus.ACTIVE);
        Autopay saved = autopayRepository.save(autopay);

        reminderService.cancelPendingReminders(autopayId);
        reminderService.createDefaultReminders(saved);
        return saved;
    }

    @Transactional
    public Autopay cancelAutopay(Long autopayId, Long userId) {
        Autopay autopay = getAutopayById(autopayId, userId);

        if (autopay.getStatus() == AutopayStatus.CANCELLED) {
            throw new IllegalStateException("Autopay is already CANCELLED");
        }

        autopay.setStatus(AutopayStatus.CANCELLED);
        Autopay saved = autopayRepository.save(autopay);

        reminderService.cancelPendingReminders(autopayId);
        return saved;
    }

    @Transactional(readOnly = true)
    public BigDecimal calculateMonthlyRecurringTotal(Long userId) {
        return billingCalculationService.calculateTotalMonthlyRecurring(getActiveAutopaysByUserId(userId));
    }

    @Transactional
    public AutopayResponse addAutopayDto(Long userId, Autopay autopay) {
        return toEnrichedDto(addAutopay(userId, autopay));
    }

    @Transactional(readOnly = true)
    public List<AutopayResponse> getAutopaysForUserDto(Long userId) {
        List<Autopay> autopays = getAutopaysByUserId(userId);
        List<AutopayResponse> responses = new ArrayList<>();
        for (Autopay autopay : autopays) {
            responses.add(toEnrichedDto(autopay));
        }
        return responses;
    }

    /**
     * Searches, filters, sorts, and paginates the authenticated user's subscriptions.
     */
    @Transactional(readOnly = true)
    public PageResponse<AutopayResponse> searchAutopaysDto(Long userId, String query, String category,
                                                           AutopayStatus status, String sortBy,
                                                           String sortDir, int page, int size) {
        List<Autopay> all = getAutopaysByUserId(userId);
        String q = query != null ? query.trim().toLowerCase() : "";
        String cat = category != null ? category.trim() : "";

        List<Autopay> filtered = new ArrayList<>();
        for (Autopay ap : all) {
            if (status != null && ap.getStatus() != status) {
                continue;
            }
            if (!cat.isEmpty() && !"ALL".equalsIgnoreCase(cat)) {
                String apCat = ap.getCategory() != null ? ap.getCategory() : "Other";
                if (!apCat.equalsIgnoreCase(cat)) {
                    continue;
                }
            }
            if (!q.isEmpty()) {
                String merchant = ap.getMerchantName() != null ? ap.getMerchantName().toLowerCase() : "";
                String desc = ap.getDescription() != null ? ap.getDescription().toLowerCase() : "";
                String method = ap.getPaymentMethod() != null ? ap.getPaymentMethod().toLowerCase() : "";
                if (!merchant.contains(q) && !desc.contains(q) && !method.contains(q)) {
                    continue;
                }
            }
            filtered.add(ap);
        }

        Comparator<Autopay> comparator = switch (sortBy != null ? sortBy : "nextPaymentDate") {
            case "amount" -> Comparator.comparing(Autopay::getAmount, Comparator.nullsLast(BigDecimal::compareTo));
            case "merchantName" -> Comparator.comparing(
                    ap -> ap.getMerchantName() != null ? ap.getMerchantName().toLowerCase() : "");
            case "createdAt" -> Comparator.comparing(Autopay::getCreatedAt, Comparator.nullsLast(LocalDateTimeComparator::compare));
            default -> Comparator.comparing(Autopay::getNextPaymentDate, Comparator.nullsLast(LocalDate::compareTo));
        };
        if ("desc".equalsIgnoreCase(sortDir)) {
            comparator = comparator.reversed();
        }
        filtered.sort(comparator);

        int safeSize = Math.max(1, Math.min(size, 200));
        int safePage = Math.max(0, page);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        List<AutopayResponse> pageContent = new ArrayList<>();
        for (int i = fromIndex; i < toIndex; i++) {
            pageContent.add(toEnrichedDto(filtered.get(i)));
        }
        return new PageResponse<>(pageContent, safePage, safeSize, filtered.size());
    }

    @Transactional(readOnly = true)
    public AutopayResponse getAutopayByIdDto(Long autopayId, Long userId) {
        return toEnrichedDto(getAutopayById(autopayId, userId));
    }

    @Transactional
    public AutopayResponse updateAutopayDto(Long autopayId, Long userId, Autopay updatedData) {
        return toEnrichedDto(updateAutopay(autopayId, userId, updatedData));
    }

    @Transactional
    public AutopayResponse updateAutopayDto(Long autopayId, Long userId, Autopay updatedData,
                                            LocalDate priceEffectiveDate, String changeSource) {
        return toEnrichedDto(updateAutopay(autopayId, userId, updatedData, priceEffectiveDate, changeSource));
    }

    @Transactional
    public AutopayResponse pauseAutopayDto(Long autopayId, Long userId) {
        return toEnrichedDto(pauseAutopay(autopayId, userId));
    }

    @Transactional
    public AutopayResponse resumeAutopayDto(Long autopayId, Long userId) {
        return toEnrichedDto(resumeAutopay(autopayId, userId));
    }

    @Transactional
    public AutopayResponse cancelAutopayDto(Long autopayId, Long userId) {
        return toEnrichedDto(cancelAutopay(autopayId, userId));
    }

    @Transactional(readOnly = true)
    public AutopaySummaryResponse getAutopaySummary(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }

        List<Autopay> allAutopays = autopayRepository.findByUserId(userId);
        List<Autopay> activeAutopays = new ArrayList<>();
        List<AutopayResponse> upcomingPayments = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (Autopay autopay : allAutopays) {
            if (autopay.getStatus() == AutopayStatus.ACTIVE) {
                activeAutopays.add(autopay);
                if (autopay.getNextPaymentDate() != null && !autopay.getNextPaymentDate().isBefore(today)) {
                    upcomingPayments.add(toEnrichedDto(autopay));
                }
            }
        }
        upcomingPayments.sort(Comparator.comparing(AutopayResponse::getNextPaymentDate));

        BigDecimal monthlyTotal = billingCalculationService.calculateTotalMonthlyRecurring(activeAutopays);
        long pendingRemindersCount = reminderService.getPendingRemindersCountByUserId(userId);

        List<Reminder> allReminders = reminderService.getRemindersByUserId(userId);
        List<ReminderResponse> recentReminders = new ArrayList<>();
        int limit = Math.min(5, allReminders.size());
        for (int i = 0; i < limit; i++) {
            recentReminders.add(ReminderResponse.fromEntity(allReminders.get(i)));
        }

        AutopaySummaryResponse summary = new AutopaySummaryResponse();
        summary.setActiveAutopaysCount(activeAutopays.size());
        summary.setTotalAutopaysCount(allAutopays.size());
        summary.setMonthlyRecurringTotal(monthlyTotal);
        summary.setUpcomingPaymentsCount(upcomingPayments.size());
        summary.setPendingRemindersCount(pendingRemindersCount);
        summary.setUpcomingPayments(upcomingPayments);
        summary.setRecentReminders(recentReminders);
        return summary;
    }

    public AutopayResponse toEnrichedDto(Autopay autopay) {
        AutopayResponse dto = AutopayResponse.fromEntity(autopay);
        dto.setMonthlyEquivalent(billingCalculationService.calculateMonthlyEquivalent(
                autopay.getAmount(), autopay.getBillingCycle(), autopay.getCustomIntervalDays()));
        dto.setYearlyEquivalent(billingCalculationService.calculateYearlyProjected(
                autopay.getAmount(), autopay.getBillingCycle(), autopay.getCustomIntervalDays()));
        dto.setOverdue(billingCalculationService.isOverdue(autopay, LocalDate.now()));
        return dto;
    }

    private void validateNewAutopayFields(Autopay autopay) {
        if (autopay.getMerchantName() == null || autopay.getMerchantName().isBlank()) {
            throw new IllegalArgumentException("Merchant name cannot be null or blank");
        }
        if (autopay.getAmount() == null || autopay.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Autopay amount must be greater than zero");
        }
        if (autopay.getBillingCycle() == null) {
            throw new IllegalArgumentException("Billing cycle cannot be null");
        }
        if (autopay.getBillingCycle() == BillingCycle.CUSTOM) {
            billingCalculationService.validateCustomInterval(autopay.getCustomIntervalDays());
        } else {
            autopay.setCustomIntervalDays(null);
        }
        if (autopay.getNextPaymentDate() == null) {
            throw new IllegalArgumentException("Next payment date cannot be null");
        }
        if (autopay.getPaymentMethod() == null || autopay.getPaymentMethod().isBlank()) {
            throw new IllegalArgumentException("Payment method cannot be null or blank");
        }
    }

    private void applyStatusTransition(Autopay existing, AutopayStatus oldStatus, AutopayStatus targetStatus) {
        if (targetStatus == null || targetStatus.equals(oldStatus)) {
            return;
        }
        if (oldStatus == AutopayStatus.ACTIVE
                && targetStatus != AutopayStatus.PAUSED
                && targetStatus != AutopayStatus.CANCELLED) {
            throw new IllegalStateException("ACTIVE autopay can only transition to PAUSED or CANCELLED");
        }
        if (oldStatus == AutopayStatus.PAUSED
                && targetStatus != AutopayStatus.ACTIVE
                && targetStatus != AutopayStatus.CANCELLED) {
            throw new IllegalStateException("PAUSED autopay can only transition to ACTIVE or CANCELLED");
        }
        existing.setStatus(targetStatus);
    }

    private void applyUpdatedFields(Autopay existing, Autopay updatedData) {
        if (updatedData.getMerchantName() != null) {
            if (updatedData.getMerchantName().isBlank()) {
                throw new IllegalArgumentException("Merchant name cannot be blank");
            }
            existing.setMerchantName(updatedData.getMerchantName());
        }
        if (updatedData.getAmount() != null) {
            if (updatedData.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Amount must be greater than zero");
            }
            existing.setAmount(updatedData.getAmount());
        }
        if (updatedData.getBillingCycle() != null) {
            existing.setBillingCycle(updatedData.getBillingCycle());
        }
        if (updatedData.getCustomIntervalDays() != null) {
            existing.setCustomIntervalDays(updatedData.getCustomIntervalDays());
        }
        if (updatedData.getStartDate() != null) {
            existing.setStartDate(updatedData.getStartDate());
        }
        if (updatedData.getNextPaymentDate() != null) {
            existing.setNextPaymentDate(updatedData.getNextPaymentDate());
        }
        if (updatedData.getPaymentMethod() != null) {
            if (updatedData.getPaymentMethod().isBlank()) {
                throw new IllegalArgumentException("Payment method cannot be blank");
            }
            existing.setPaymentMethod(updatedData.getPaymentMethod());
        }
        if (updatedData.getDescription() != null) {
            existing.setDescription(updatedData.getDescription().isBlank() ? null : updatedData.getDescription().trim());
        }
        if (updatedData.getCategory() != null && !updatedData.getCategory().isBlank()) {
            existing.setCategory(updatedData.getCategory().trim());
        }
        if (updatedData.getCurrency() != null && !updatedData.getCurrency().isBlank()) {
            existing.setCurrency(updatedData.getCurrency().trim().toUpperCase());
        }
        if (updatedData.getNotes() != null) {
            existing.setNotes(updatedData.getNotes().isBlank() ? null : updatedData.getNotes().trim());
        }
    }

    private void syncRemindersAfterUpdate(Autopay saved, AutopayStatus oldStatus, LocalDate oldNextPaymentDate) {
        AutopayStatus newStatus = saved.getStatus();
        boolean dateChanged = saved.getNextPaymentDate() != null
                && !saved.getNextPaymentDate().equals(oldNextPaymentDate);

        if (newStatus == AutopayStatus.PAUSED || newStatus == AutopayStatus.CANCELLED) {
            reminderService.cancelPendingReminders(saved.getId());
        } else if (oldStatus == AutopayStatus.PAUSED && newStatus == AutopayStatus.ACTIVE) {
            reminderService.cancelPendingReminders(saved.getId());
            reminderService.createDefaultReminders(saved);
        } else if (newStatus == AutopayStatus.ACTIVE && dateChanged) {
            reminderService.cancelPendingReminders(saved.getId());
            reminderService.createDefaultReminders(saved);
        }
    }

    private static class LocalDateTimeComparator {
        static int compare(java.time.LocalDateTime a, java.time.LocalDateTime b) {
            return a.compareTo(b);
        }
    }
}
