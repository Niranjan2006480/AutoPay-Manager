package com.autopaymanager.dto.response;

import java.math.BigDecimal;

public class InsightResponse {

    private String id;
    private String type;
    private String severity; // INFO, WARNING, ALERT
    private String title;
    private String message;
    private String recommendation;
    private Long relatedAutopayId;
    private Long relatedTrialId;
    private BigDecimal impactAmount;

    public InsightResponse() {
    }

    public InsightResponse(String id, String type, String severity, String title,
                           String message, String recommendation,
                           Long relatedAutopayId, Long relatedTrialId, BigDecimal impactAmount) {
        this.id = id;
        this.type = type;
        this.severity = severity;
        this.title = title;
        this.message = message;
        this.recommendation = recommendation;
        this.relatedAutopayId = relatedAutopayId;
        this.relatedTrialId = relatedTrialId;
        this.impactAmount = impactAmount;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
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

    public String getRecommendation() {
        return recommendation;
    }

    public void setRecommendation(String recommendation) {
        this.recommendation = recommendation;
    }

    public Long getRelatedAutopayId() {
        return relatedAutopayId;
    }

    public void setRelatedAutopayId(Long relatedAutopayId) {
        this.relatedAutopayId = relatedAutopayId;
    }

    public Long getRelatedTrialId() {
        return relatedTrialId;
    }

    public void setRelatedTrialId(Long relatedTrialId) {
        this.relatedTrialId = relatedTrialId;
    }

    public BigDecimal getImpactAmount() {
        return impactAmount;
    }

    public void setImpactAmount(BigDecimal impactAmount) {
        this.impactAmount = impactAmount;
    }
}
