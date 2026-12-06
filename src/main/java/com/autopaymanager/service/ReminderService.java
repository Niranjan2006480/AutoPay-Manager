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
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final AutopayRepository autopayRepository;

    // Constructor injection
    public ReminderService(ReminderRepository reminderRepository, AutopayRepository autopayRepository) {
        this.reminderRepository = reminderRepository;
        this.autopayRepository = autopayRepository;
    }

    /**
     * Generates default reminders: 7 days before, 1 day before, and on the payment date (0 days before).
     * Only ACTIVE autopays can receive reminders (PAUSED and CANCELLED autopays cannot).
     * Filters out past dates and duplicate pending reminders.
     */
    @Transactional
    public List<Reminder> createDefaultReminders(Autopay autopay) {
        if (autopay == null || autopay.getNextPaymentDate() == null) {
            return Collections.emptyList();
        }

        // ACTIVE autopays can receive reminders; PAUSED and CANCELLED must not
        if (autopay.getStatus() != AutopayStatus.ACTIVE) {
            return Collections.emptyList();
        }

        LocalDate nextPaymentDate = autopay.getNextPaymentDate();
        LocalDate today = LocalDate.now();

        // Standard reminder schedule: 7 days before, 1 day before, and payment day (0 days before)
        int[] daysBeforeOptions = {7, 1, 0};

        // Fetch existing reminders for this autopay to prevent duplicates
        List<Reminder> existingReminders = reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopay.getId());

        List<Reminder> remindersToSave = new ArrayList<>();

        for (int daysBefore : daysBeforeOptions) {
            LocalDate reminderDate = nextPaymentDate.minusDays(daysBefore);

            // Do not generate reminders with dates in the past
            if (reminderDate.isBefore(today)) {
                continue;
            }

            // Check if a reminder for this date and daysBefore already exists and is not CANCELLED
            boolean alreadyExists = existingReminders.stream().anyMatch(r ->
                    r.getDaysBefore().equals(daysBefore)
                            && r.getReminderDate().equals(reminderDate)
                            && r.getReminderStatus() != ReminderStatus.CANCELLED
            );

            if (!alreadyExists) {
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
     * Processes all PENDING reminders whose scheduled date has arrived (reminderDate <= today).
     * - If associated autopay is ACTIVE -> marks reminder as SENT.
     * - If associated autopay is PAUSED or CANCELLED -> marks reminder as CANCELLED.
     * - Saves updated records and prevents reprocessing.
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
                // Autopay is active: scheduled date arrived, mark as SENT
                reminder.setReminderStatus(ReminderStatus.SENT);
            } else {
                // Autopay is paused or cancelled: mark reminder as CANCELLED
                reminder.setReminderStatus(ReminderStatus.CANCELLED);
            }

            updatedReminders.add(reminder);
        }

        return reminderRepository.saveAll(updatedReminders);
    }

    /**
     * Returns reminders for a particular autopay ordered by date ascending.
     */
    @Transactional(readOnly = true)
    public List<Reminder> getRemindersByAutopayId(Long autopayId) {
        if (autopayId == null) {
            throw new IllegalArgumentException("Autopay ID cannot be null");
        }
        return reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopayId);
    }

    /**
     * Returns all reminders belonging to a particular user via their autopays.
     */
    @Transactional(readOnly = true)
    public List<Reminder> getRemindersByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return reminderRepository.findByAutopayUserIdOrderByReminderDateAsc(userId);
    }

    /**
     * Counts pending reminders for a particular user.
     */
    @Transactional(readOnly = true)
    public long getPendingRemindersCountByUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return getRemindersByUserId(userId).stream()
                .filter(r -> r.getReminderStatus() == ReminderStatus.PENDING)
                .count();
    }

    /**
     * Returns PENDING reminders scheduled for a specific date.
     */
    @Transactional(readOnly = true)
    public List<Reminder> getPendingRemindersForDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Date cannot be null");
        }
        return reminderRepository.findByReminderDateAndReminderStatus(date, ReminderStatus.PENDING);
    }

    /**
     * Cancels all PENDING reminders for an autopay.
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

    /**
     * Marks a reminder as SENT.
     */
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

    /**
     * Returns all reminders for the authenticated user mapped to DTOs.
     */
    @Transactional(readOnly = true)
    public List<ReminderResponse> getRemindersForUserDto(Long userId) {
        return getRemindersByUserId(userId).stream()
                .map(ReminderResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Returns reminders for a specific autopay after verifying autopay existence and user ownership.
     */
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

        return reminderRepository.findByAutopayIdOrderByReminderDateAsc(autopayId).stream()
                .map(ReminderResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Marks a PENDING reminder as SENT after verifying ownership.
     * Cancelled reminders cannot be marked SENT, and already SENT history is preserved.
     */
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

    /**
     * Cancels a PENDING reminder after verifying ownership.
     * Only PENDING reminders can be cancelled; SENT reminder history is preserved.
     */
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

    /**
     * Loads a reminder and verifies that its associated autopay belongs to userId.
     */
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
}
