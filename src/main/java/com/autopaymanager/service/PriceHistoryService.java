package com.autopaymanager.service;

import com.autopaymanager.dto.response.PriceHistoryResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.SubscriptionPriceHistory;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.SubscriptionPriceHistoryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tracks real subscription price changes whenever an Autopay amount is updated.
 * Never fabricates historical price entries.
 */
@Service
public class PriceHistoryService {

    private final SubscriptionPriceHistoryRepository priceHistoryRepository;
    private final AutopayRepository autopayRepository;
    private final BillingCalculationService billingCalculationService;

    public PriceHistoryService(SubscriptionPriceHistoryRepository priceHistoryRepository,
                               AutopayRepository autopayRepository,
                               BillingCalculationService billingCalculationService) {
        this.priceHistoryRepository = priceHistoryRepository;
        this.autopayRepository = autopayRepository;
        this.billingCalculationService = billingCalculationService;
    }

    @Transactional
    public SubscriptionPriceHistory recordPriceChange(Autopay autopay, BigDecimal previousAmount,
                                                      BigDecimal newAmount, LocalDate effectiveDate,
                                                      String changeSource) {
        if (autopay == null || previousAmount == null || newAmount == null) {
            return null;
        }
        if (previousAmount.compareTo(newAmount) == 0) {
            return null;
        }
        SubscriptionPriceHistory entry = new SubscriptionPriceHistory();
        entry.setAutopay(autopay);
        entry.setUser(autopay.getUser());
        entry.setPreviousAmount(previousAmount);
        entry.setNewAmount(newAmount);
        entry.setCurrency(autopay.getCurrency() != null ? autopay.getCurrency() : "INR");
        entry.setEffectiveDate(effectiveDate != null ? effectiveDate : LocalDate.now());
        entry.setChangeSource(changeSource != null && !changeSource.isBlank() ? changeSource.trim() : "MANUAL_UPDATE");
        return priceHistoryRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<PriceHistoryResponse> getPriceHistoryForAutopay(Long autopayId, Long userId) {
        Autopay autopay = autopayRepository.findById(autopayId)
                .orElseThrow(() -> new ResourceNotFoundException("Autopay not found with id: " + autopayId));
        if (!autopay.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Autopay does not belong to user id: " + userId);
        }
        List<SubscriptionPriceHistory> entries =
                priceHistoryRepository.findByAutopayIdAndUserIdOrderByChangedAtDescIdDesc(autopayId, userId);
        return toResponses(entries);
    }

    @Transactional(readOnly = true)
    public List<PriceHistoryResponse> getPriceHistoryForUser(Long userId) {
        List<SubscriptionPriceHistory> entries =
                priceHistoryRepository.findByUserIdOrderByChangedAtDescIdDesc(userId);
        return toResponses(entries);
    }

    private List<PriceHistoryResponse> toResponses(List<SubscriptionPriceHistory> entries) {
        List<PriceHistoryResponse> out = new ArrayList<>();
        for (SubscriptionPriceHistory entry : entries) {
            Autopay ap = entry.getAutopay();
            BigDecimal prevAnnual = billingCalculationService.calculateYearlyProjected(
                    entry.getPreviousAmount(), ap.getBillingCycle(), ap.getCustomIntervalDays());
            BigDecimal newAnnual = billingCalculationService.calculateYearlyProjected(
                    entry.getNewAmount(), ap.getBillingCycle(), ap.getCustomIntervalDays());
            out.add(PriceHistoryResponse.fromEntity(entry, newAnnual.subtract(prevAnnual)));
        }
        return out;
    }
}
