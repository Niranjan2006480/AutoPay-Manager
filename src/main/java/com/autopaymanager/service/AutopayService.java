package com.autopaymanager.service;

import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.dto.response.AutopaySummaryResponse;
import com.autopaymanager.dto.response.ReminderResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.User;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AutopayService {

    private final AutopayRepository autopayRepository;
    private final UserRepository userRepository;
    private final ReminderService reminderService;

    // Constructor injection
    public AutopayService(AutopayRepository autopayRepository,
                          UserRepository userRepository,
                          ReminderService reminderService) {
        this.autopayRepository = autopayRepository;
        this.userRepository = userRepository;
        this.reminderService = reminderService;
    }

    /**
     * Adds a new autopay for a user.
     * Validates user existence and amount, saves the autopay, and creates default reminders if ACTIVE.
     */
    @Transactional
    public Autopay addAutopay(Long userId, Autopay autopay) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        if (autopay == null) {
            throw new IllegalArgumentException("Autopay data cannot be null");
        }

        // Find the user and verify existence
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        // Validate mandatory fields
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

        if (autopay.getStatus() == null) {
            autopay.setStatus(AutopayStatus.ACTIVE);
        }

        // Assign user ownership
        autopay.setUser(user);

        // Save autopay record
        Autopay savedAutopay = autopayRepository.save(autopay);

        // Only create default reminders if ACTIVE
        if (savedAutopay.getStatus() == AutopayStatus.ACTIVE) {
            reminderService.createDefaultReminders(savedAutopay);
        }

        return savedAutopay;
    }

    /**
     * Returns all autopays belonging to a particular user.
     */
    @Transactional(readOnly = true)
    public List<Autopay> getAutopaysByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return autopayRepository.findByUserId(userId);
    }

    /**
     * Returns only ACTIVE autopays belonging to a particular user.
     */
    @Transactional(readOnly = true)
    public List<Autopay> getActiveAutopaysByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return autopayRepository.findByUserIdAndStatus(userId, AutopayStatus.ACTIVE);
    }

    /**
     * Retrieves an autopay by ID only if it belongs to the given user.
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
     * Updates an existing autopay.
     * Validates fields before updating and avoids replacing existing mandatory values with null.
     * Preserves original ID, user ownership, and createdAt.
     * Disallows reactivating CANCELLED records.
     * Handles reminders for PAUSED, CANCELLED, and ACTIVE state transitions or next payment date changes.
     */
    @Transactional
    public Autopay updateAutopay(Long autopayId, Long userId, Autopay updatedData) {
        if (updatedData == null) {
            throw new IllegalArgumentException("Updated autopay data cannot be null");
        }

        Autopay existing = getAutopayById(autopayId, userId);

        LocalDate oldNextPaymentDate = existing.getNextPaymentDate();
        AutopayStatus oldStatus = existing.getStatus();

        // Enforce rule: CANCELLED autopay cannot be modified, paused, or reactivated
        if (oldStatus == AutopayStatus.CANCELLED) {
            throw new IllegalStateException("Cannot update or reactivate a CANCELLED autopay");
        }

        // Validate and update status with strict transition rules
        if (updatedData.getStatus() != null && !updatedData.getStatus().equals(oldStatus)) {
            AutopayStatus targetStatus = updatedData.getStatus();

            if (oldStatus == AutopayStatus.ACTIVE) {
                if (targetStatus != AutopayStatus.PAUSED && targetStatus != AutopayStatus.CANCELLED) {
                    throw new IllegalStateException("ACTIVE autopay can only transition to PAUSED or CANCELLED");
                }
            } else if (oldStatus == AutopayStatus.PAUSED) {
                if (targetStatus != AutopayStatus.ACTIVE && targetStatus != AutopayStatus.CANCELLED) {
                    throw new IllegalStateException("PAUSED autopay can only transition to ACTIVE or CANCELLED");
                }
            }

            existing.setStatus(targetStatus);
        }

        // Validate and update merchantName (do not replace with null/blank)
        if (updatedData.getMerchantName() != null) {
            if (updatedData.getMerchantName().isBlank()) {
                throw new IllegalArgumentException("Merchant name cannot be blank");
            }
            existing.setMerchantName(updatedData.getMerchantName());
        }

        // Validate and update amount (must be positive, do not replace with null)
        if (updatedData.getAmount() != null) {
            if (updatedData.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Amount must be greater than zero");
            }
            existing.setAmount(updatedData.getAmount());
        }

        // Validate and update billingCycle (do not replace with null)
        if (updatedData.getBillingCycle() != null) {
            existing.setBillingCycle(updatedData.getBillingCycle());
        }

        // Validate and update nextPaymentDate (do not replace with null)
        if (updatedData.getNextPaymentDate() != null) {
            existing.setNextPaymentDate(updatedData.getNextPaymentDate());
        }

        // Validate and update paymentMethod (do not replace with null/blank)
        if (updatedData.getPaymentMethod() != null) {
            if (updatedData.getPaymentMethod().isBlank()) {
                throw new IllegalArgumentException("Payment method cannot be blank");
            }
            existing.setPaymentMethod(updatedData.getPaymentMethod());
        }

        // Save updated record (preserves original ID, user, and createdAt)
        Autopay saved = autopayRepository.save(existing);

        AutopayStatus newStatus = saved.getStatus();
        LocalDate newNextPaymentDate = saved.getNextPaymentDate();
        boolean dateChanged = newNextPaymentDate != null && !newNextPaymentDate.equals(oldNextPaymentDate);

        // Reminder behavior handling:
        // 1. If autopay transitioned to PAUSED or CANCELLED, cancel all pending reminders
        if (newStatus == AutopayStatus.PAUSED || newStatus == AutopayStatus.CANCELLED) {
            reminderService.cancelPendingReminders(autopayId);
        }
        // 2. If autopay was PAUSED and resumed to ACTIVE, generate reminders for next payment date
        else if (oldStatus == AutopayStatus.PAUSED && newStatus == AutopayStatus.ACTIVE) {
            reminderService.cancelPendingReminders(autopayId);
            reminderService.createDefaultReminders(saved);
        }
        // 3. If autopay remains ACTIVE and nextPaymentDate changed, cancel old pending and generate new
        else if (newStatus == AutopayStatus.ACTIVE && dateChanged) {
            reminderService.cancelPendingReminders(autopayId);
            reminderService.createDefaultReminders(saved);
        }

        return saved;
    }

    /**
     * Pauses an ACTIVE autopay and cancels its pending reminders.
     * Only ACTIVE autopays can be paused.
     */
    @Transactional
    public Autopay pauseAutopay(Long autopayId, Long userId) {
        Autopay autopay = getAutopayById(autopayId, userId);

        if (autopay.getStatus() != AutopayStatus.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE autopays can be paused. Current status: " + autopay.getStatus());
        }

        autopay.setStatus(AutopayStatus.PAUSED);
        Autopay saved = autopayRepository.save(autopay);

        // Cancel pending reminders
        reminderService.cancelPendingReminders(autopayId);
        return saved;
    }

    /**
     * Resumes a PAUSED autopay to ACTIVE and generates fresh reminders.
     * Only PAUSED autopays can be resumed. CANCELLED autopays cannot be resumed.
     */
    @Transactional
    public Autopay resumeAutopay(Long autopayId, Long userId) {
        Autopay autopay = getAutopayById(autopayId, userId);

        if (autopay.getStatus() != AutopayStatus.PAUSED) {
            throw new IllegalStateException("Only PAUSED autopays can be resumed. Current status: " + autopay.getStatus());
        }

        autopay.setStatus(AutopayStatus.ACTIVE);
        Autopay saved = autopayRepository.save(autopay);

        // Clear any old pending reminders and generate fresh reminders for next payment date
        reminderService.cancelPendingReminders(autopayId);
        reminderService.createDefaultReminders(saved);
        return saved;
    }

    /**
     * Cancels an autopay permanently and cancels its pending reminders.
     * Preserves payment history. CANCELLED is permanent.
     */
    @Transactional
    public Autopay cancelAutopay(Long autopayId, Long userId) {
        Autopay autopay = getAutopayById(autopayId, userId);

        if (autopay.getStatus() == AutopayStatus.CANCELLED) {
            throw new IllegalStateException("Autopay is already CANCELLED");
        }

        autopay.setStatus(AutopayStatus.CANCELLED);
        Autopay saved = autopayRepository.save(autopay);

        // Cancel pending reminders while preserving payment history
        reminderService.cancelPendingReminders(autopayId);

        return saved;
    }

    /**
     * Calculates the monthly equivalent of all ACTIVE autopays for a user.
     * Rounded to 2 decimal places using RoundingMode.HALF_UP.
     */
    @Transactional(readOnly = true)
    public BigDecimal calculateMonthlyRecurringTotal(Long userId) {
        List<Autopay> activeAutopays = getActiveAutopaysByUserId(userId);

        BigDecimal total = BigDecimal.ZERO;

        for (Autopay autopay : activeAutopays) {
            BigDecimal amount = autopay.getAmount();
            BillingCycle cycle = autopay.getBillingCycle();

            if (amount == null || cycle == null) {
                continue;
            }

            BigDecimal monthlyAmount;

            switch (cycle) {
                case MONTHLY -> monthlyAmount = amount;
                case WEEKLY -> monthlyAmount = amount
                        .multiply(BigDecimal.valueOf(52))
                        .divide(BigDecimal.valueOf(12), 4, RoundingMode.HALF_UP);
                case QUARTERLY -> monthlyAmount = amount
                        .divide(BigDecimal.valueOf(3), 4, RoundingMode.HALF_UP);
                case YEARLY -> monthlyAmount = amount
                        .divide(BigDecimal.valueOf(12), 4, RoundingMode.HALF_UP);
                default -> monthlyAmount = amount;
            }

            total = total.add(monthlyAmount);
        }

        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Creates an autopay and maps the saved entity to an AutopayResponse DTO within the transaction.
     */
    @Transactional
    public AutopayResponse addAutopayDto(Long userId, Autopay autopay) {
        return AutopayResponse.fromEntity(addAutopay(userId, autopay));
    }

    /**
     * Returns all autopays belonging to a user mapped to DTOs inside a read-only transaction.
     */
    @Transactional(readOnly = true)
    public List<AutopayResponse> getAutopaysForUserDto(Long userId) {
        return getAutopaysByUserId(userId).stream()
                .map(AutopayResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Returns a single autopay belonging to a user mapped to a DTO inside a read-only transaction.
     */
    @Transactional(readOnly = true)
    public AutopayResponse getAutopayByIdDto(Long autopayId, Long userId) {
        return AutopayResponse.fromEntity(getAutopayById(autopayId, userId));
    }

    /**
     * Updates an autopay and returns its updated DTO inside the transaction.
     */
    @Transactional
    public AutopayResponse updateAutopayDto(Long autopayId, Long userId, Autopay updatedData) {
        return AutopayResponse.fromEntity(updateAutopay(autopayId, userId, updatedData));
    }

    /**
     * Pauses an autopay and returns its updated DTO inside the transaction.
     */
    @Transactional
    public AutopayResponse pauseAutopayDto(Long autopayId, Long userId) {
        return AutopayResponse.fromEntity(pauseAutopay(autopayId, userId));
    }

    /**
     * Resumes an autopay and returns its updated DTO inside the transaction.
     */
    @Transactional
    public AutopayResponse resumeAutopayDto(Long autopayId, Long userId) {
        return AutopayResponse.fromEntity(resumeAutopay(autopayId, userId));
    }

    /**
     * Permanently cancels an autopay (status = CANCELLED) and returns its DTO inside the transaction.
     */
    @Transactional
    public AutopayResponse cancelAutopayDto(Long autopayId, Long userId) {
        return AutopayResponse.fromEntity(cancelAutopay(autopayId, userId));
    }

    /**
     * Builds the dashboard summary DTO for a user, reusing the exact same metrics
     * and calculations shown in DashboardView.
     */
    @Transactional(readOnly = true)
    public AutopaySummaryResponse getAutopaySummary(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }

        List<Autopay> allAutopays = getAutopaysByUserId(userId);
        List<Autopay> activeAutopays = getActiveAutopaysByUserId(userId);
        BigDecimal monthlyTotal = calculateMonthlyRecurringTotal(userId);

        LocalDate today = LocalDate.now();
        List<AutopayResponse> upcomingPayments = activeAutopays.stream()
                .filter(a -> a.getNextPaymentDate() != null && !a.getNextPaymentDate().isBefore(today))
                .map(AutopayResponse::fromEntity)
                .collect(Collectors.toList());

        long pendingRemindersCount = reminderService.getPendingRemindersCountByUserId(userId);
        List<ReminderResponse> recentReminders = reminderService.getRemindersByUserId(userId).stream()
                .limit(5)
                .map(ReminderResponse::fromEntity)
                .collect(Collectors.toList());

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
}
