package com.autopaymanager.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public class UpdatePreferenceRequest {

    @NotBlank(message = "Reminder intervals are required")
    @Size(max = 64, message = "Reminder intervals must not exceed 64 characters")
    private String reminderDaysCsv;

    @NotBlank(message = "Default currency is required")
    @Size(max = 10, message = "Currency must not exceed 10 characters")
    private String defaultCurrency;

    @NotBlank(message = "Timezone is required")
    @Size(max = 64, message = "Timezone must not exceed 64 characters")
    private String timezoneId;

    @NotNull(message = "High spend threshold is required")
    @DecimalMin(value = "1.00", message = "High spend threshold must be positive")
    private BigDecimal highSpendThreshold;

    @NotNull
    private Boolean inAppNotificationsEnabled;

    @NotNull
    private Boolean overdueAlertsEnabled;

    @NotNull
    private Boolean trialRemindersEnabled;

    public UpdatePreferenceRequest() {
    }

    public String getReminderDaysCsv() {
        return reminderDaysCsv;
    }

    public void setReminderDaysCsv(String reminderDaysCsv) {
        this.reminderDaysCsv = reminderDaysCsv;
    }

    public String getDefaultCurrency() {
        return defaultCurrency;
    }

    public void setDefaultCurrency(String defaultCurrency) {
        this.defaultCurrency = defaultCurrency;
    }

    public String getTimezoneId() {
        return timezoneId;
    }

    public void setTimezoneId(String timezoneId) {
        this.timezoneId = timezoneId;
    }

    public BigDecimal getHighSpendThreshold() {
        return highSpendThreshold;
    }

    public void setHighSpendThreshold(BigDecimal highSpendThreshold) {
        this.highSpendThreshold = highSpendThreshold;
    }

    public Boolean getInAppNotificationsEnabled() {
        return inAppNotificationsEnabled;
    }

    public void setInAppNotificationsEnabled(Boolean inAppNotificationsEnabled) {
        this.inAppNotificationsEnabled = inAppNotificationsEnabled;
    }

    public Boolean getOverdueAlertsEnabled() {
        return overdueAlertsEnabled;
    }

    public void setOverdueAlertsEnabled(Boolean overdueAlertsEnabled) {
        this.overdueAlertsEnabled = overdueAlertsEnabled;
    }

    public Boolean getTrialRemindersEnabled() {
        return trialRemindersEnabled;
    }

    public void setTrialRemindersEnabled(Boolean trialRemindersEnabled) {
        this.trialRemindersEnabled = trialRemindersEnabled;
    }
}
