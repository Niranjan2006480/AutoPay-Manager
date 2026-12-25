package com.autopaymanager.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_preferences")
public class UserPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "reminder_days_csv", nullable = false, length = 64)
    private String reminderDaysCsv = "7,1,0";

    @Column(name = "default_currency", nullable = false, length = 10)
    private String defaultCurrency = "INR";

    @Column(name = "timezone_id", nullable = false, length = 64)
    private String timezoneId = "Asia/Kolkata";

    @Column(name = "high_spend_threshold", nullable = false, precision = 12, scale = 2)
    private BigDecimal highSpendThreshold = new BigDecimal("10000.00");

    @Column(name = "in_app_notifications_enabled", nullable = false)
    private Boolean inAppNotificationsEnabled = Boolean.TRUE;

    @Column(name = "overdue_alerts_enabled", nullable = false)
    private Boolean overdueAlertsEnabled = Boolean.TRUE;

    @Column(name = "trial_reminders_enabled", nullable = false)
    private Boolean trialRemindersEnabled = Boolean.TRUE;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public UserPreference() {
    }

    public UserPreference(User user) {
        this.user = user;
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        this.updatedAt = this.createdAt;
        normalizeDefaults();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        normalizeDefaults();
    }

    private void normalizeDefaults() {
        if (this.reminderDaysCsv == null || this.reminderDaysCsv.isBlank()) {
            this.reminderDaysCsv = "7,1,0";
        }
        if (this.defaultCurrency == null || this.defaultCurrency.isBlank()) {
            this.defaultCurrency = "INR";
        }
        if (this.timezoneId == null || this.timezoneId.isBlank()) {
            this.timezoneId = "Asia/Kolkata";
        }
        if (this.highSpendThreshold == null || this.highSpendThreshold.compareTo(BigDecimal.ZERO) <= 0) {
            this.highSpendThreshold = new BigDecimal("10000.00");
        }
        if (this.inAppNotificationsEnabled == null) {
            this.inAppNotificationsEnabled = Boolean.TRUE;
        }
        if (this.overdueAlertsEnabled == null) {
            this.overdueAlertsEnabled = Boolean.TRUE;
        }
        if (this.trialRemindersEnabled == null) {
            this.trialRemindersEnabled = Boolean.TRUE;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
