package com.autopaymanager.dto.request;

import java.time.LocalDate;

public class SnoozeReminderRequest {

    private LocalDate snoozeUntil;
    private Integer snoozeDays;

    public SnoozeReminderRequest() {
    }

    public LocalDate getSnoozeUntil() {
        return snoozeUntil;
    }

    public void setSnoozeUntil(LocalDate snoozeUntil) {
        this.snoozeUntil = snoozeUntil;
    }

    public Integer getSnoozeDays() {
        return snoozeDays;
    }

    public void setSnoozeDays(Integer snoozeDays) {
        this.snoozeDays = snoozeDays;
    }
}
