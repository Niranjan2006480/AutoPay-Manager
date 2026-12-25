package com.autopaymanager.dto.response;

import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Response DTO representing a scheduled payment Reminder and its associated autopay summary fields.
 */
public class ReminderResponse {

    private Long id;
    private Long autopayId;
    private String merchantName;
    private BigDecimal amount;
    private String currency;
    private LocalDate reminderDate;
    private Integer daysBefore;
    private ReminderStatus reminderStatus;
    private Boolean isRead;
    private LocalDateTime readAt;
    private LocalDate snoozedUntil;
    private LocalDateTime dismissedAt;
    private String reminderType;
    private String title;
    private String message;
    private boolean overdue;
    private boolean dueToday;
    private LocalDateTime createdAt;

    public ReminderResponse() {
    }

    /**
     * Maps a Reminder entity to a ReminderResponse DTO.
     *
     * @param reminder the Reminder entity
     * @return mapped ReminderResponse
     */
    public static ReminderResponse fromEntity(Reminder reminder) {
        ReminderResponse response = new ReminderResponse();
        response.setId(reminder.getId());
        if (reminder.getAutopay() != null) {
            response.setAutopayId(reminder.getAutopay().getId());
            response.setMerchantName(reminder.getAutopay().getMerchantName());
            response.setAmount(reminder.getAutopay().getAmount());
            response.setCurrency(reminder.getAutopay().getCurrency() != null ? reminder.getAutopay().getCurrency() : "INR");
        }
        response.setReminderDate(reminder.getReminderDate());
        response.setDaysBefore(reminder.getDaysBefore());
        response.setReminderStatus(reminder.getReminderStatus());
        response.setIsRead(reminder.getIsRead() != null ? reminder.getIsRead() : Boolean.FALSE);
        response.setReadAt(reminder.getReadAt());
        response.setSnoozedUntil(reminder.getSnoozedUntil());
        response.setDismissedAt(reminder.getDismissedAt());
        response.setReminderType(reminder.getReminderType() != null ? reminder.getReminderType() : "SUBSCRIPTION");
        response.setTitle(reminder.getTitle());
        response.setMessage(reminder.getMessage());
        LocalDate today = LocalDate.now();
        boolean activePending = reminder.getReminderStatus() == ReminderStatus.PENDING
                || reminder.getReminderStatus() == ReminderStatus.SNOOZED;
        response.setDueToday(activePending && reminder.getReminderDate() != null && reminder.getReminderDate().isEqual(today));
        response.setOverdue(activePending && reminder.getReminderDate() != null && reminder.getReminderDate().isBefore(today));
        response.setCreatedAt(reminder.getCreatedAt());
        return response;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAutopayId() {
        return autopayId;
    }

    public void setAutopayId(Long autopayId) {
        this.autopayId = autopayId;
    }

    public String getMerchantName() {
        return merchantName;
    }

    public void setMerchantName(String merchantName) {
        this.merchantName = merchantName;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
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

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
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

    public boolean isOverdue() {
        return overdue;
    }

    public void setOverdue(boolean overdue) {
        this.overdue = overdue;
    }

    public boolean isDueToday() {
        return dueToday;
    }

    public void setDueToday(boolean dueToday) {
        this.dueToday = dueToday;
    }
}
