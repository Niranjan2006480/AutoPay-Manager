package com.autopaymanager.dto.response;

import com.autopaymanager.entity.InAppNotification;
import com.autopaymanager.entity.NotificationType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class NotificationResponse {

    private Long id;
    private Long autopayId;
    private Long reminderId;
    private Long trialId;
    private NotificationType notificationType;
    private String title;
    private String message;
    private LocalDate dueDate;
    private BigDecimal amount;
    private String currency;
    private Boolean isRead;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;

    public NotificationResponse() {
    }

    public static NotificationResponse fromEntity(InAppNotification n) {
        NotificationResponse r = new NotificationResponse();
        r.setId(n.getId());
        r.setAutopayId(n.getAutopay() != null ? n.getAutopay().getId() : null);
        r.setReminderId(n.getReminder() != null ? n.getReminder().getId() : null);
        r.setTrialId(n.getTrial() != null ? n.getTrial().getId() : null);
        r.setNotificationType(n.getNotificationType());
        r.setTitle(n.getTitle());
        r.setMessage(n.getMessage());
        r.setDueDate(n.getDueDate());
        r.setAmount(n.getAmount());
        r.setCurrency(n.getCurrency());
        r.setIsRead(n.getIsRead());
        r.setReadAt(n.getReadAt());
        r.setCreatedAt(n.getCreatedAt());
        return r;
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

    public Long getReminderId() {
        return reminderId;
    }

    public void setReminderId(Long reminderId) {
        this.reminderId = reminderId;
    }

    public Long getTrialId() {
        return trialId;
    }

    public void setTrialId(Long trialId) {
        this.trialId = trialId;
    }

    public NotificationType getNotificationType() {
        return notificationType;
    }

    public void setNotificationType(NotificationType notificationType) {
        this.notificationType = notificationType;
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

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
