package com.autopaymanager.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * JPA Entity mapped to the 'reminders' table in MySQL.
 * Stores scheduled pre-payment alerts (7 days before, 1 day before, and payment day) for an Autopay.
 */
@Entity
@Table(name = "reminders")
public class Reminder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "Reminder date is required")
    @Column(name = "reminder_date", nullable = false)
    private LocalDate reminderDate;

    @NotNull(message = "Days before is required")
    @Min(value = 0, message = "Days before cannot be negative")
    @Column(name = "days_before", nullable = false)
    private Integer daysBefore;

    @NotNull(message = "Reminder status is required")
    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_status", nullable = false)
    private ReminderStatus reminderStatus;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "is_read", nullable = false)
    private Boolean isRead = Boolean.FALSE;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "snoozed_until")
    private LocalDate snoozedUntil;

    @Column(name = "dismissed_at")
    private LocalDateTime dismissedAt;

    @Column(name = "reminder_type", nullable = false, length = 32)
    private String reminderType = "SUBSCRIPTION";

    @Column(name = "title", length = 200)
    private String title;

    @Column(name = "message", length = 500)
    private String message;

    @Column(name = "dedupe_key", unique = true, length = 160)
    private String dedupeKey;

    // Foreign key 'autopay_id' references autopays(id). Kept LAZY and fetched via @EntityGraph for safe DTO mapping.
    @NotNull(message = "Autopay is required")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "autopay_id", nullable = false)
    private Autopay autopay;

    public Reminder() {
    }

    public Reminder(LocalDate reminderDate, Integer daysBefore, ReminderStatus reminderStatus, Autopay autopay) {
        this.reminderDate = reminderDate;
        this.daysBefore = daysBefore;
        this.reminderStatus = reminderStatus;
        this.autopay = autopay;
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.isRead == null) {
            this.isRead = Boolean.FALSE;
        }
        if (this.reminderType == null || this.reminderType.isBlank()) {
            this.reminderType = "SUBSCRIPTION";
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getReminderDate() {
        return reminderDate;
    }

    public void setReminderDate(LocalDate reminderDate) {
        this.reminderDate = reminderDate;
    }

    public Integer getDaysBefore() {
        return daysBefore;
    }

    public void setDaysBefore(Integer daysBefore) {
        this.daysBefore = daysBefore;
    }

    public ReminderStatus getReminderStatus() {
        return reminderStatus;
    }

    public void setReminderStatus(ReminderStatus reminderStatus) {
        this.reminderStatus = reminderStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Autopay getAutopay() {
        return autopay;
    }

    public void setAutopay(Autopay autopay) {
        this.autopay = autopay;
    }

    public Boolean getIsRead() {
        return isRead;
    }

    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }

    public LocalDate getSnoozedUntil() {
        return snoozedUntil;
    }

    public void setSnoozedUntil(LocalDate snoozedUntil) {
        this.snoozedUntil = snoozedUntil;
    }

    public LocalDateTime getDismissedAt() {
        return dismissedAt;
    }

    public void setDismissedAt(LocalDateTime dismissedAt) {
        this.dismissedAt = dismissedAt;
    }

    public String getReminderType() {
        return reminderType;
    }

    public void setReminderType(String reminderType) {
        this.reminderType = reminderType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getDedupeKey() {
        return dedupeKey;
    }

    public void setDedupeKey(String dedupeKey) {
        this.dedupeKey = dedupeKey;
    }
}
