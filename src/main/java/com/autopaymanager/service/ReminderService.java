package com.autopaymanager.service;

import com.autopaymanager.dto.response.ReminderResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.ReminderRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service class managing payment reminders:
 * automatic creation (7 days, 1 day, and 0 days before next payment),
 * daily due-date processing, and ownership-checked status updates.
 */
@Service
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final AutopayRepository autopayRepository;

    public ReminderService(ReminderRepository reminderRepository, AutopayRepository autopayRepository) {
        this.reminderRepository = reminderRepository;
        this.autopayRepository = autopayRepository;
    }

    /**
     * Generates default reminders (7 days before, 1 day before, and on the payment date)
     * for ACTIVE autopays. Past dates and non-cancelled duplicates are skipped.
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
        int[] daysBeforeOptions = {7, 1, 0};

        List<Reminder> existingReminders = reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopay.getId());
        List<Reminder> remindersToSave = new ArrayList<>();

        for (int daysBefore : daysBeforeOptions) {
            LocalDate reminderDate = nextPaymentDate.minusDays(daysBefore);

            // Skip dates already in the past
            if (reminderDate.isBefore(today)) {
                continue;
            }

            if (!hasActiveReminder(existingReminders, daysBefore, reminderDate)) {
                Reminder reminder = new Reminder();
                reminder.setAutopay(autopay);
                reminder.setReminderDate(reminderDate);
                reminder.setDaysBefore(daysBefore);
                reminder.setReminderStatus(ReminderStatus.PENDING);
                remindersToSave.add(reminder);
            }
        }

        if (!remindersToSave.isEmpty()) {
            return reminderRepository.saveAll(remindersToSave);
        }
        return Collections.emptyList();
    }

    /**
     * Runs during the daily 9:00 AM IST job to mark due PENDING reminders as SENT (if ACTIVE)
     * or CANCELLED (if PAUSED or CANCELLED).
     */
    @Transactional
    public List<Reminder> processDueReminders() {
        LocalDate today = LocalDate.now();
        List<Reminder> dueReminders = reminderRepository
                .findByReminderDateLessThanEqualAndReminderStatusOrderByReminderDateAsc(today, ReminderStatus.PENDING);

        if (dueReminders.isEmpty()) {
            return Collections.emptyList();
        }

        List<Reminder> updatedReminders = new ArrayList<>();
        for (Reminder reminder : dueReminders) {
            Autopay autopay = reminder.getAutopay();
            if (autopay != null && autopay.getStatus() == AutopayStatus.ACTIVE) {
                reminder.setReminderStatus(ReminderStatus.SENT);
            } else {
                reminder.setReminderStatus(ReminderStatus.CANCELLED);
            }
            updatedReminders.add(reminder);
        }

        return reminderRepository.saveAll(updatedReminders);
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

    /**
     * Counts PENDING reminders for a user using a direct COUNT query.
     */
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

    /**
     * Cancels all PENDING reminders belonging to an autopay when paused, cancelled, or rescheduled.
     */
    @Transactional
    public void cancelPendingReminders(Long autopayId) {
        if (autopayId == null) {
            throw new IllegalArgumentException("Autopay ID cannot be null");
        }

        List<Reminder> reminders = reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopayId);
        List<Reminder> toUpdate = new ArrayList<>();

        for (Reminder reminder : reminders) {
            if (reminder.getReminderStatus() == ReminderStatus.PENDING) {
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

        if (reminder.getReminderStatus() == ReminderStatus.CANCELLED) {
            throw new IllegalStateException("Cancelled reminder cannot be marked as SENT");
        }
        if (reminder.getReminderStatus() == ReminderStatus.SENT) {
            throw new IllegalStateException("Reminder is already marked as SENT");
        }

        reminder.setReminderStatus(ReminderStatus.SENT);
        Reminder saved = reminderRepository.save(reminder);
        return ReminderResponse.fromEntity(saved);
    }

    @Transactional
    public ReminderResponse cancelReminderForUser(Long reminderId, Long userId) {
        Reminder reminder = getOwnedReminder(reminderId, userId);

        if (reminder.getReminderStatus() != ReminderStatus.PENDING) {
            throw new IllegalStateException("Only PENDING reminders can be cancelled. Current status: "
                    + reminder.getReminderStatus());
        }

        reminder.setReminderStatus(ReminderStatus.CANCELLED);
        Reminder saved = reminderRepository.save(reminder);
        return ReminderResponse.fromEntity(saved);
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
            boolean notCancelled = existing.getReminderStatus() != ReminderStatus.CANCELLED;
            if (sameOffset && sameDate && notCancelled) {
                return true;
            }
        }
        return false;
    }

    private List<ReminderResponse> toResponseList(List<Reminder> reminders) {
        List<ReminderResponse> responses = new ArrayList<>();
        for (Reminder reminder : reminders) {
            responses.add(ReminderResponse.fromEntity(reminder));
        }
        return responses;
    }
}
