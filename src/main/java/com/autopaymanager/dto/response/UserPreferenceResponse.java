package com.autopaymanager.dto.response;

import com.autopaymanager.entity.UserPreference;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class UserPreferenceResponse {

    private String reminderDaysCsv;
    private String defaultCurrency;
    private String timezoneId;
    private BigDecimal highSpendThreshold;
    private Boolean inAppNotificationsEnabled;
    private Boolean overdueAlertsEnabled;
    private Boolean trialRemindersEnabled;
    private LocalDateTime updatedAt;

    public UserPreferenceResponse() {
    }

    public static UserPreferenceResponse fromEntity(UserPreference pref) {
        UserPreferenceResponse r = new UserPreferenceResponse();
        r.setReminderDaysCsv(pref.getReminderDaysCsv());
        r.setDefaultCurrency(pref.getDefaultCurrency());
        r.setTimezoneId(pref.getTimezoneId());
        r.setHighSpendThreshold(pref.getHighSpendThreshold());
        r.setInAppNotificationsEnabled(pref.getInAppNotificationsEnabled());
        r.setOverdueAlertsEnabled(pref.getOverdueAlertsEnabled());
        r.setTrialRemindersEnabled(pref.getTrialRemindersEnabled());
        r.setUpdatedAt(pref.getUpdatedAt());
        return r;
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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
