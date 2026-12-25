package com.autopaymanager.dto.response;

import com.autopaymanager.entity.SubscriptionPriceHistory;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class PriceHistoryResponse {

    private Long id;
    private Long autopayId;
    private String merchantName;
    private BigDecimal previousAmount;
    private BigDecimal newAmount;
    private BigDecimal difference;
    private BigDecimal percentageChange;
    private BigDecimal estimatedAnnualImpact;
    private String currency;
    private LocalDate effectiveDate;
    private String changeSource;
    private LocalDateTime changedAt;

    public PriceHistoryResponse() {
    }

    public static PriceHistoryResponse fromEntity(SubscriptionPriceHistory h, BigDecimal annualImpact) {
        PriceHistoryResponse r = new PriceHistoryResponse();
        r.setId(h.getId());
        if (h.getAutopay() != null) {
            r.setAutopayId(h.getAutopay().getId());
            r.setMerchantName(h.getAutopay().getMerchantName());
        }
        r.setPreviousAmount(h.getPreviousAmount());
        r.setNewAmount(h.getNewAmount());
        BigDecimal diff = h.getNewAmount().subtract(h.getPreviousAmount()).setScale(2, RoundingMode.HALF_UP);
        r.setDifference(diff);
        if (h.getPreviousAmount().compareTo(BigDecimal.ZERO) > 0) {
            r.setPercentageChange(diff.multiply(BigDecimal.valueOf(100))
                    .divide(h.getPreviousAmount(), 2, RoundingMode.HALF_UP));
        } else {
            r.setPercentageChange(BigDecimal.ZERO);
        }
        r.setEstimatedAnnualImpact(annualImpact != null ? annualImpact.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        r.setCurrency(h.getCurrency());
        r.setEffectiveDate(h.getEffectiveDate());
        r.setChangeSource(h.getChangeSource());
        r.setChangedAt(h.getChangedAt());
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

    public String getMerchantName() {
        return merchantName;
    }

    public void setMerchantName(String merchantName) {
        this.merchantName = merchantName;
    }

    public BigDecimal getPreviousAmount() {
        return previousAmount;
    }

    public void setPreviousAmount(BigDecimal previousAmount) {
        this.previousAmount = previousAmount;
    }

    public BigDecimal getNewAmount() {
        return newAmount;
    }

    public void setNewAmount(BigDecimal newAmount) {
        this.newAmount = newAmount;
    }

    public BigDecimal getDifference() {
        return difference;
    }

    public void setDifference(BigDecimal difference) {
        this.difference = difference;
    }

    public BigDecimal getPercentageChange() {
        return percentageChange;
    }

    public void setPercentageChange(BigDecimal percentageChange) {
        this.percentageChange = percentageChange;
    }

    public BigDecimal getEstimatedAnnualImpact() {
        return estimatedAnnualImpact;
    }

    public void setEstimatedAnnualImpact(BigDecimal estimatedAnnualImpact) {
        this.estimatedAnnualImpact = estimatedAnnualImpact;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public void setEffectiveDate(LocalDate effectiveDate) {
        this.effectiveDate = effectiveDate;
    }

    public String getChangeSource() {
        return changeSource;
    }

    public void setChangeSource(String changeSource) {
        this.changeSource = changeSource;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }

    public void setChangedAt(LocalDateTime changedAt) {
        this.changedAt = changedAt;
    }
}
