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
    private LocalDate reminderDate;
    private Integer daysBefore;
    private ReminderStatus reminderStatus;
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
        }
        response.setReminderDate(reminder.getReminderDate());
        response.setDaysBefore(reminder.getDaysBefore());
        response.setReminderStatus(reminder.getReminderStatus());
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
}
