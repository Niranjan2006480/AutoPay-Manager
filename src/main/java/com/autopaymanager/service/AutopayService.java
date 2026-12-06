package com.autopaymanager.service;

import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.dto.response.AutopaySummaryResponse;
import com.autopaymanager.dto.response.ReminderResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.User;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service class handling all business logic for recurring autopay mandates:
 * creation, updates, pause/resume/cancel lifecycle, monthly expense math, and dashboard summary.
 */
@Service
public class AutopayService {

    private final AutopayRepository autopayRepository;
    private final UserRepository userRepository;
    private final ReminderService reminderService;

    public AutopayService(AutopayRepository autopayRepository,
                          UserRepository userRepository,
                          ReminderService reminderService) {
        this.autopayRepository = autopayRepository;
        this.userRepository = userRepository;
        this.reminderService = reminderService;
    }

    /**
     * Adds a new autopay for the given user, saves it in MySQL,
     * and generates default reminders (7 days, 1 day, and payment day) if ACTIVE.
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

        // Link owner user before saving
        autopay.setUser(user);
        Autopay savedAutopay = autopayRepository.save(autopay);

        if (savedAutopay.getStatus() == AutopayStatus.ACTIVE) {
            reminderService.createDefaultReminders(savedAutopay);
        }

        return savedAutopay;
    }

    /**
     * Returns all autopays owned by a user.
     */
    @Transactional(readOnly = true)
    public List<Autopay> getAutopaysByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return autopayRepository.findByUserId(userId);
    }

    /**
     * Returns only ACTIVE autopays owned by a user.
     */
    @Transactional(readOnly = true)
    public List<Autopay> getActiveAutopaysByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return autopayRepository.findByUserIdAndStatus(userId, AutopayStatus.ACTIVE);
    }

    /**
     * Loads an autopay by ID and verifies that it belongs to userId.
     */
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

    /**
     * Updates an existing ACTIVE or PAUSED autopay and syncs its reminders if the status
     * or next payment date changed. CANCELLED records cannot be modified or reactivated.
     */
    @Transactional
    public Autopay updateAutopay(Long autopayId, Long userId, Autopay updatedData) {
        if (updatedData == null) {
            throw new IllegalArgumentException("Updated autopay data cannot be null");
        }

        Autopay existing = getAutopayById(autopayId, userId);
        LocalDate oldNextPaymentDate = existing.getNextPaymentDate();
        AutopayStatus oldStatus = existing.getStatus();

        if (oldStatus == AutopayStatus.CANCELLED) {
            throw new IllegalStateException("Cannot update or reactivate a CANCELLED autopay");
        }

        applyStatusTransition(existing, oldStatus, updatedData.getStatus());
        applyUpdatedFields(existing, updatedData);

        Autopay saved = autopayRepository.save(existing);
        syncRemindersAfterUpdate(saved, oldStatus, oldNextPaymentDate);
        return saved;
    }

    /**
     * Pauses an ACTIVE autopay and cancels all of its pending reminders.
     */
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

    /**
     * Resumes a PAUSED autopay back to ACTIVE and generates fresh pending reminders.
     */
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

    /**
     * Permanently cancels an autopay while keeping the row and payment history in MySQL.
     */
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

    /**
     * Converts every ACTIVE autopay belonging to the user into a monthly cost
     * and returns the total rounded to 2 decimal places.
     */
    @Transactional(readOnly = true)
    public BigDecimal calculateMonthlyRecurringTotal(Long userId) {
        List<Autopay> activeAutopays = getActiveAutopaysByUserId(userId);
        return sumMonthlyTotal(activeAutopays);
    }

    @Transactional
    public AutopayResponse addAutopayDto(Long userId, Autopay autopay) {
        return AutopayResponse.fromEntity(addAutopay(userId, autopay));
    }

    @Transactional(readOnly = true)
    public List<AutopayResponse> getAutopaysForUserDto(Long userId) {
        List<Autopay> autopays = getAutopaysByUserId(userId);
        List<AutopayResponse> responses = new ArrayList<>();
        for (Autopay autopay : autopays) {
            responses.add(AutopayResponse.fromEntity(autopay));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public AutopayResponse getAutopayByIdDto(Long autopayId, Long userId) {
        return AutopayResponse.fromEntity(getAutopayById(autopayId, userId));
    }

    @Transactional
    public AutopayResponse updateAutopayDto(Long autopayId, Long userId, Autopay updatedData) {
        return AutopayResponse.fromEntity(updateAutopay(autopayId, userId, updatedData));
    }

    @Transactional
    public AutopayResponse pauseAutopayDto(Long autopayId, Long userId) {
        return AutopayResponse.fromEntity(pauseAutopay(autopayId, userId));
    }

    @Transactional
    public AutopayResponse resumeAutopayDto(Long autopayId, Long userId) {
        return AutopayResponse.fromEntity(resumeAutopay(autopayId, userId));
    }

    @Transactional
    public AutopayResponse cancelAutopayDto(Long autopayId, Long userId) {
        return AutopayResponse.fromEntity(cancelAutopay(autopayId, userId));
    }

    /**
     * Builds the dashboard summary DTO for GET /api/autopays/summary in simple loops
     * so we avoid duplicate database queries.
     */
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
                    upcomingPayments.add(AutopayResponse.fromEntity(autopay));
                }
            }
        }

        BigDecimal monthlyTotal = sumMonthlyTotal(activeAutopays);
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
        if (updatedData.getNextPaymentDate() != null) {
            existing.setNextPaymentDate(updatedData.getNextPaymentDate());
        }
        if (updatedData.getPaymentMethod() != null) {
            if (updatedData.getPaymentMethod().isBlank()) {
                throw new IllegalArgumentException("Payment method cannot be blank");
            }
            existing.setPaymentMethod(updatedData.getPaymentMethod());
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

    private BigDecimal sumMonthlyTotal(List<Autopay> activeAutopays) {
        BigDecimal total = BigDecimal.ZERO;
        for (Autopay autopay : activeAutopays) {
            BigDecimal amount = autopay.getAmount();
            BillingCycle cycle = autopay.getBillingCycle();
            if (amount == null || cycle == null) {
                continue;
            }
            total = total.add(convertToMonthlyAmount(amount, cycle));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal convertToMonthlyAmount(BigDecimal amount, BillingCycle cycle) {
        if (cycle == BillingCycle.MONTHLY) {
            return amount;
        } else if (cycle == BillingCycle.WEEKLY) {
            return amount.multiply(BigDecimal.valueOf(52)).divide(BigDecimal.valueOf(12), 4, RoundingMode.HALF_UP);
        } else if (cycle == BillingCycle.QUARTERLY) {
            return amount.divide(BigDecimal.valueOf(3), 4, RoundingMode.HALF_UP);
        } else if (cycle == BillingCycle.YEARLY) {
            return amount.divide(BigDecimal.valueOf(12), 4, RoundingMode.HALF_UP);
        }
        return amount;
    }
}
