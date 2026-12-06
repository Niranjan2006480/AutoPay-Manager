package com.autopaymanager.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Spring Scheduler for executing recurring payment reminder jobs.
 * Runs daily at 9:00 AM IST (Asia/Kolkata) to process due reminders.
 */
@Component
public class ReminderScheduler {

    private final ReminderService reminderService;

    // Constructor injection
    public ReminderScheduler(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    /**
     * Scheduled daily task at 9:00 AM in the Asia/Kolkata timezone.
     * Evaluates all PENDING reminders due on or before today and updates their status.
     */
    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Kolkata")
    public void runScheduledReminderCheck() {
        reminderService.processDueReminders();
    }
}
