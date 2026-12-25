package com.autopaymanager.service;

import com.autopaymanager.dto.response.ReminderResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.FreeTrial;
import com.autopaymanager.entity.NotificationType;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import com.autopaymanager.entity.TrialStatus;
import com.autopaymanager.entity.UserPreference;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.FreeTrialRepository;
import com.autopaymanager.repository.ReminderRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service managing automated payment reminders:
 * - Idempotent generation with unique dedupe_key (prevents duplicates across restarts).
 * - Respects user-configured reminder intervals (default: 7, 1, 0 days before payment).
 * - Generates persistent in-app notifications for due, overdue, and expiring free trial alerts.
 * - Supports snooze, dismiss, mark read/unread, mark sent, and cancel.
 * - Never advances an Autopay's nextPaymentDate merely because a reminder was sent.
 */
@Service
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final AutopayRepository autopayRepository;
    private final FreeTrialRepository freeTrialRepository;
    private final UserPreferenceService userPreferenceService;
    private final NotificationService notificationService;

    public ReminderService(ReminderRepository reminderRepository,
                           AutopayRepository autopayRepository,
                           FreeTrialRepository freeTrialRepository,
                           UserPreferenceService userPreferenceService,
                           NotificationService notificationService) {
        this.reminderRepository = reminderRepository;
        this.autopayRepository = autopayRepository;
        this.freeTrialRepository = freeTrialRepository;
        this.userPreferenceService = userPreferenceService;
        this.notificationService = notificationService;
    }

    /**
     * Generates reminders using the owner's configured intervals (defaults to 7, 1, 0 days before).
     * Past dates and duplicate active reminders are skipped.
     */
    @Transactional
    public List<Reminder> createDefaultReminders(Autopay autopay) {
        if (autopay == null || autopay.getNextPaymentDate() == null) {
            return Collections.emptyList();
        }
        if (autopay.getStatus() != AutopayStatus.ACTIVE) {
            return Collections.emptyList();
        }

        LocalDate nextPaymentDate = autopay.getNextPaymentDate();
        LocalDate today = LocalDate.now();
        int[] daysBeforeOptions = (autopay.getUser() != null && autopay.getUser().getId() != null)
                ? userPreferenceService.getReminderOffsetsForUser(autopay.getUser().getId())
                : new int[]{7, 1, 0};

        List<Reminder> existingReminders = reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopay.getId());
        List<Reminder> remindersToSave = new ArrayList<>();

        for (int daysBefore : daysBeforeOptions) {
            LocalDate reminderDate = nextPaymentDate.minusDays(daysBefore);
            if (reminderDate.isBefore(today)) {
                continue;
            }

            String dedupeKey = "sub:" + autopay.getId() + ":" + nextPaymentDate + ":" + daysBefore;
            if (hasActiveReminder(existingReminders, daysBefore, reminderDate)
                    || reminderRepository.existsByDedupeKey(dedupeKey)) {
                continue;
            }

            Reminder reminder = new Reminder();
            reminder.setAutopay(autopay);
            reminder.setReminderDate(reminderDate);
            reminder.setDaysBefore(daysBefore);
            reminder.setReminderStatus(ReminderStatus.PENDING);
            reminder.setReminderType("SUBSCRIPTION");
            reminder.setIsRead(Boolean.FALSE);
            reminder.setTitle(buildReminderTitle(autopay, daysBefore));
            reminder.setMessage(buildReminderMessage(autopay, daysBefore, nextPaymentDate));
            reminder.setDedupeKey(dedupeKey);
            remindersToSave.add(reminder);
        }

        if (!remindersToSave.isEmpty()) {
            return reminderRepository.saveAll(remindersToSave);
        }
        return Collections.emptyList();
    }

    /**
     * Runs during the scheduled job (and safely across restarts):
     * 1. Reactivates SNOOZED reminders whose snoozedUntil <= today.
     * 2. Marks due PENDING reminders as SENT (if ACTIVE) or CANCELLED (if PAUSED/CANCELLED) and emits in-app notifications.
     * 3. Generates idempotent overdue alerts for ACTIVE subscriptions past nextPaymentDate.
     * 4. Generates idempotent expiry reminders for ACTIVE free trials ending within 7 days.
     */
    @Transactional
    public List<Reminder> processDueReminders() {
        LocalDate today = LocalDate.now();

        // 1. Reactivate snoozed reminders whose snooze date has arrived
        List<Reminder> dueSnoozed = reminderRepository
                .findByReminderStatusAndSnoozedUntilLessThanEqual(ReminderStatus.SNOOZED, today);
        for (Reminder snoozed : dueSnoozed) {
            snoozed.setReminderStatus(ReminderStatus.PENDING);
            snoozed.setReminderDate(today);
            snoozed.setSnoozedUntil(null);
        }
        if (!dueSnoozed.isEmpty()) {
            reminderRepository.saveAll(dueSnoozed);
        }

        // 2. Process due PENDING reminders (never advances Autopay.nextPaymentDate!)
        List<Reminder> dueReminders = reminderRepository
                .findByReminderDateLessThanEqualAndReminderStatusOrderByReminderDateAsc(today, ReminderStatus.PENDING);

        List<Reminder> updatedReminders = new ArrayList<>();
        for (Reminder reminder : dueReminders) {
            Autopay autopay = reminder.getAutopay();
            if (autopay != null && autopay.getStatus() == AutopayStatus.ACTIVE) {
                reminder.setReminderStatus(ReminderStatus.SENT);
                if (autopay.getUser() != null) {
                    UserPreference pref = userPreferenceService.getOrCreatePreference(autopay.getUser().getId());
                    if (Boolean.TRUE.equals(pref.getInAppNotificationsEnabled())) {
                        NotificationType nType = (reminder.getDaysBefore() != null && reminder.getDaysBefore() == 0)
                                ? NotificationType.REMINDER_DUE_TODAY
                                : NotificationType.REMINDER_UPCOMING;
                        String title = reminder.getTitle() != null ? reminder.getTitle()
                                : buildReminderTitle(autopay, reminder.getDaysBefore() != null ? reminder.getDaysBefore() : 0);
                        String message = reminder.getMessage() != null ? reminder.getMessage()
                                : buildReminderMessage(autopay, reminder.getDaysBefore() != null ? reminder.getDaysBefore() : 0,
                                        autopay.getNextPaymentDate());
                        notificationService.createIdempotent(
                                autopay.getUser(),
                                autopay,
                                reminder,
                                null,
                                nType,
                                title,
                                message,
                                autopay.getNextPaymentDate(),
                                autopay.getAmount(),
                                autopay.getCurrency(),
                                "notif-rem:" + reminder.getId()
                        );
                    }
                }
            } else {
                reminder.setReminderStatus(ReminderStatus.CANCELLED);
            }
            updatedReminders.add(reminder);
        }

        if (!updatedReminders.isEmpty()) {
            reminderRepository.saveAll(updatedReminders);
        }

        // 3. Emit idempotent overdue payment alerts (one per subscription per day)
        processOverdueSubscriptionNotifications(today);

        // 4. Emit idempotent free trial expiry notifications
        processExpiringTrialNotifications(today);

        return updatedReminders;
    }

    private void processOverdueSubscriptionNotifications(LocalDate today) {
        List<Autopay> activeAutopays = autopayRepository.findByStatus(AutopayStatus.ACTIVE);
        for (Autopay autopay : activeAutopays) {
            if (autopay.getNextPaymentDate() == null || !autopay.getNextPaymentDate().isBefore(today)) {
                continue;
            }
            if (autopay.getUser() == null) {
                continue;
            }
            UserPreference pref = userPreferenceService.getOrCreatePreference(autopay.getUser().getId());
            if (!Boolean.TRUE.equals(pref.getInAppNotificationsEnabled())
                    || !Boolean.TRUE.equals(pref.getOverdueAlertsEnabled())) {
                continue;
            }
            String dedupeKey = "overdue:" + autopay.getId() + ":" + autopay.getNextPaymentDate() + ":" + today;
            notificationService.createIdempotent(
                    autopay.getUser(),
                    autopay,
                    null,
                    null,
                    NotificationType.PAYMENT_OVERDUE,
                    "Overdue payment: " + autopay.getMerchantName(),
                    autopay.getMerchantName() + " (" + autopay.getCurrency() + " " + autopay.getAmount()
                            + ") was due on " + autopay.getNextPaymentDate()
                            + ". Record a transaction if already paid or update the billing date.",
                    autopay.getNextPaymentDate(),
                    autopay.getAmount(),
                    autopay.getCurrency(),
                    dedupeKey
            );
        }
    }

    private void processExpiringTrialNotifications(LocalDate today) {
        LocalDate horizon = today.plusDays(7);
        List<FreeTrial> trials = freeTrialRepository.findByStatusAndTrialExpiryDateLessThanEqual(TrialStatus.ACTIVE, horizon);
        for (FreeTrial trial : trials) {
            if (trial.getUser() == null) {
                continue;
            }
            UserPreference pref = userPreferenceService.getOrCreatePreference(trial.getUser().getId());
            if (!Boolean.TRUE.equals(pref.getInAppNotificationsEnabled())
                    || !Boolean.TRUE.equals(pref.getTrialRemindersEnabled())) {
                continue;
            }
            boolean isExpired = trial.getTrialExpiryDate().isBefore(today);
            if (isExpired) {
                trial.setStatus(TrialStatus.EXPIRED);
                freeTrialRepository.save(trial);
            }
            String dedupeKey = "trial:" + trial.getId() + ":" + (isExpired ? "expired" : "expiring-" + today);
            NotificationType type = isExpired ? NotificationType.TRIAL_EXPIRED : NotificationType.TRIAL_EXPIRING;
            String title = isExpired
                    ? "Free trial expired: " + trial.getMerchantName()
                    : "Free trial ending soon: " + trial.getMerchantName();
            String msg = isExpired
                    ? "Your free trial for " + trial.getMerchantName() + " expired on " + trial.getTrialExpiryDate()
                            + ". Confirm whether you cancelled it with the merchant or convert it to a tracked subscription."
                    : "Your free trial for " + trial.getMerchantName() + " expires on " + trial.getTrialExpiryDate()
                            + " (first charge " + trial.getCurrency() + " " + trial.getFirstPaidAmount() + ").";
            notificationService.createIdempotent(
                    trial.getUser(),
                    null,
                    null,
                    trial,
                    type,
                    title,
                    msg,
                    trial.getTrialExpiryDate(),
                    trial.getFirstPaidAmount(),
                    trial.getCurrency(),
                    dedupeKey
            );
        }
    }

    @Transactional(readOnly = true)
    public List<Reminder> getRemindersByAutopayId(Long autopayId) {
        if (autopayId == null) {
            throw new IllegalArgumentException("Autopay ID cannot be null");
        }
        return reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopayId);
    }

    @Transactional(readOnly = true)
    public List<Reminder> getRemindersByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return reminderRepository.findByAutopayUserIdOrderByReminderDateAsc(userId);
    }

    @Transactional(readOnly = true)
    public long getPendingRemindersCountByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return reminderRepository.countByAutopayUserIdAndReminderStatus(userId, ReminderStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public List<Reminder> getPendingRemindersForDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Date cannot be null");
        }
        return reminderRepository.findByReminderDateAndReminderStatus(date, ReminderStatus.PENDING);
    }

    @Transactional
    public void cancelPendingReminders(Long autopayId) {
        if (autopayId == null) {
            throw new IllegalArgumentException("Autopay ID cannot be null");
        }

        List<Reminder> reminders = reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopayId);
        List<Reminder> toUpdate = new ArrayList<>();

        for (Reminder reminder : reminders) {
            if (reminder.getReminderStatus() == ReminderStatus.PENDING
                    || reminder.getReminderStatus() == ReminderStatus.SNOOZED) {
                reminder.setReminderStatus(ReminderStatus.CANCELLED);
                toUpdate.add(reminder);
            }
        }

        if (!toUpdate.isEmpty()) {
            reminderRepository.saveAll(toUpdate);
        }
    }

    @Transactional
    public Reminder markReminderAsSent(Long reminderId) {
        if (reminderId == null) {
            throw new IllegalArgumentException("Reminder ID cannot be null");
        }
        Reminder reminder = reminderRepository.findById(reminderId)
                .orElseThrow(() -> new ResourceNotFoundException("Reminder not found with id: " + reminderId));
        reminder.setReminderStatus(ReminderStatus.SENT);
        return reminderRepository.save(reminder);
    }

    @Transactional(readOnly = true)
    public List<ReminderResponse> getRemindersForUserDto(Long userId) {
        return toResponseList(getRemindersByUserId(userId));
    }

    @Transactional(readOnly = true)
    public List<ReminderResponse> getRemindersByAutopayIdForUserDto(Long autopayId, Long userId) {
        if (autopayId == null || userId == null) {
            throw new IllegalArgumentException("Autopay ID and User ID cannot be null");
        }

        Autopay autopay = autopayRepository.findById(autopayId)
                .orElseThrow(() -> new ResourceNotFoundException("Autopay not found with id: " + autopayId));

        if (!autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Autopay does not belong to user id: " + userId);
        }

        return toResponseList(reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopayId));
    }

    @Transactional
    public ReminderResponse markReminderAsSentForUser(Long reminderId, Long userId) {
        Reminder reminder = getOwnedReminder(reminderId, userId);

        if (reminder.getReminderStatus() == ReminderStatus.CANCELLED
                || reminder.getReminderStatus() == ReminderStatus.DISMISSED) {
            throw new IllegalStateException("Cancelled or dismissed reminder cannot be marked as SENT");
        }
        if (reminder.getReminderStatus() == ReminderStatus.SENT) {
            throw new IllegalStateException("Reminder is already marked as SENT");
        }

        reminder.setReminderStatus(ReminderStatus.SENT);
        reminder.setSnoozedUntil(null);
        Reminder saved = reminderRepository.save(reminder);
        return ReminderResponse.fromEntity(saved);
    }

    @Transactional
    public ReminderResponse cancelReminderForUser(Long reminderId, Long userId) {
        Reminder reminder = getOwnedReminder(reminderId, userId);

        if (reminder.getReminderStatus() != ReminderStatus.PENDING
                && reminder.getReminderStatus() != ReminderStatus.SNOOZED) {
            throw new IllegalStateException("Only PENDING or SNOOZED reminders can be cancelled. Current status: "
                    + reminder.getReminderStatus());
        }

        reminder.setReminderStatus(ReminderStatus.CANCELLED);
        reminder.setSnoozedUntil(null);
        Reminder saved = reminderRepository.save(reminder);
        return ReminderResponse.fromEntity(saved);
    }

    @Transactional
    public ReminderResponse markReminderReadForUser(Long reminderId, Long userId, boolean read) {
        Reminder reminder = getOwnedReminder(reminderId, userId);
        reminder.setIsRead(read);
        reminder.setReadAt(read ? LocalDateTime.now() : null);
        return ReminderResponse.fromEntity(reminderRepository.save(reminder));
    }

    @Transactional
    public ReminderResponse snoozeReminderForUser(Long reminderId, Long userId, LocalDate snoozeUntil, Integer snoozeDays) {
        Reminder reminder = getOwnedReminder(reminderId, userId);
        if (reminder.getReminderStatus() == ReminderStatus.CANCELLED
                || reminder.getReminderStatus() == ReminderStatus.DISMISSED) {
            throw new IllegalStateException("Cannot snooze a " + reminder.getReminderStatus() + " reminder");
        }
        LocalDate target = snoozeUntil;
        if (target == null) {
            int days = (snoozeDays != null && snoozeDays > 0) ? Math.min(snoozeDays, 30) : 1;
            target = LocalDate.now().plusDays(days);
        }
        if (target.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Snooze date cannot be in the past");
        }
        reminder.setReminderStatus(ReminderStatus.SNOOZED);
        reminder.setSnoozedUntil(target);
        reminder.setReminderDate(target);
        return ReminderResponse.fromEntity(reminderRepository.save(reminder));
    }

    @Transactional
    public ReminderResponse dismissReminderForUser(Long reminderId, Long userId) {
        Reminder reminder = getOwnedReminder(reminderId, userId);
        if (reminder.getReminderStatus() == ReminderStatus.DISMISSED) {
            throw new IllegalStateException("Reminder is already dismissed");
        }
        reminder.setReminderStatus(ReminderStatus.DISMISSED);
        reminder.setDismissedAt(LocalDateTime.now());
        reminder.setIsRead(Boolean.TRUE);
        if (reminder.getReadAt() == null) {
            reminder.setReadAt(LocalDateTime.now());
        }
        return ReminderResponse.fromEntity(reminderRepository.save(reminder));
    }

    private Reminder getOwnedReminder(Long reminderId, Long userId) {
        if (reminderId == null || userId == null) {
            throw new IllegalArgumentException("Reminder ID and User ID cannot be null");
        }

        Reminder reminder = reminderRepository.findById(reminderId)
                .orElseThrow(() -> new ResourceNotFoundException("Reminder not found with id: " + reminderId));

        Autopay autopay = reminder.getAutopay();
        if (autopay == null || autopay.getUser() == null || !autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Reminder does not belong to user id: " + userId);
        }

        return reminder;
    }

    private boolean hasActiveReminder(List<Reminder> existingReminders, int daysBefore, LocalDate reminderDate) {
        for (Reminder existing : existingReminders) {
            boolean sameOffset = existing.getDaysBefore().equals(daysBefore);
            boolean sameDate = existing.getReminderDate().equals(reminderDate);
            boolean notCancelled = existing.getReminderStatus() != ReminderStatus.CANCELLED
                    && existing.getReminderStatus() != ReminderStatus.DISMISSED;
            if (sameOffset && sameDate && notCancelled) {
                return true;
            }
        }
        return false;
    }

    private String buildReminderTitle(Autopay autopay, int daysBefore) {
        if (daysBefore == 0) {
            return autopay.getMerchantName() + " payment due today";
        }
        return autopay.getMerchantName() + " due in " + daysBefore + " day(s)";
    }

    private String buildReminderMessage(Autopay autopay, int daysBefore, LocalDate nextPaymentDate) {
        String curr = autopay.getCurrency() != null ? autopay.getCurrency() : "INR";
        if (daysBefore == 0) {
            return "Payment of " + curr + " " + autopay.getAmount() + " for " + autopay.getMerchantName()
                    + " is due today (" + nextPaymentDate + ") via " + autopay.getPaymentMethod() + ".";
        }
        return "Upcoming debit of " + curr + " " + autopay.getAmount() + " for " + autopay.getMerchantName()
                + " on " + nextPaymentDate + " via " + autopay.getPaymentMethod() + ".";
    }

    private List<ReminderResponse> toResponseList(List<Reminder> reminders) {
        List<ReminderResponse> responses = new ArrayList<>();
        for (Reminder reminder : reminders) {
            responses.add(ReminderResponse.fromEntity(reminder));
        }
        return responses;
    }
}
