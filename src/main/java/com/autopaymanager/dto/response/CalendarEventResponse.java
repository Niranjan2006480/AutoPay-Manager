package com.autopaymanager.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public class CalendarEventResponse {

    private String id;
    private String eventType; // PAYMENT, REMINDER, TRIAL_EXPIRY
    private LocalDate date;
    private String title;
    private String subtitle;
    private String status;
    private BigDecimal amount;
    private String currency;
    private Long autopayId;
    private Long trialId;
    private Long reminderId;

    public CalendarEventResponse() {
    }

    public CalendarEventResponse(String id, String eventType, LocalDate date, String title,
                                 String subtitle, String status, BigDecimal amount, String currency,
                                 Long autopayId, Long trialId, Long reminderId) {
        this.id = id;
        this.eventType = eventType;
        this.date = date;
        this.title = title;
        this.subtitle = subtitle;
        this.status = status;
        this.amount = amount;
        this.currency = currency;
        this.autopayId = autopayId;
        this.trialId = trialId;
        this.reminderId = reminderId;
    }

    public String getId() { return id; }
    public String getEventType() { return eventType; }
    public LocalDate getDate() { return date; }
    public String getTitle() { return title; }
    public String getSubtitle() { return subtitle; }
    public String getStatus() { return status; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Long getAutopayId() { return autopayId; }
    public Long getTrialId() { return trialId; }
    public Long getReminderId() { return reminderId; }
}
