package com.autopaymanager.service;

import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.DetectionReviewStatus;
import com.autopaymanager.entity.SubscriptionDetection;
import com.autopaymanager.entity.SubscriptionEvidence;
import com.autopaymanager.exception.DuplicateResourceException;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.SubscriptionDetectionRepository;
import com.autopaymanager.repository.SubscriptionEvidenceRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages the Subscription Discovery review inbox.
 * Keeps candidate detections strictly separate from confirmed Autopay subscriptions
 * and checks for possible duplicate subscriptions before confirmation.
 */
@Service
public class SubscriptionDetectionService {

    private final SubscriptionDetectionRepository detectionRepository;
    private final SubscriptionEvidenceRepository evidenceRepository;
    private final AutopayRepository autopayRepository;
    private final AutopayService autopayService;

    public SubscriptionDetectionService(SubscriptionDetectionRepository detectionRepository,
                                        SubscriptionEvidenceRepository evidenceRepository,
                                        AutopayRepository autopayRepository,
                                        AutopayService autopayService) {
        this.detectionRepository = detectionRepository;
        this.evidenceRepository = evidenceRepository;
        this.autopayRepository = autopayRepository;
        this.autopayService = autopayService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listDetections(Long userId, DetectionReviewStatus status, String query) {
        List<SubscriptionDetection> list = (status != null)
                ? detectionRepository.findByUserIdAndReviewStatusOrderByDetectedAtDescIdDesc(userId, status)
                : detectionRepository.findByUserIdOrderByDetectedAtDescIdDesc(userId);
        String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";

        return list.stream()
                .filter(d -> q.isEmpty()
                        || (d.getMerchantName() != null && d.getMerchantName().toLowerCase(Locale.ROOT).contains(q))
                        || (d.getEmailSubject() != null && d.getEmailSubject().toLowerCase(Locale.ROOT).contains(q))
                        || (d.getSender() != null && d.getSender().toLowerCase(Locale.ROOT).contains(q)))
                .map(d -> toDto(d, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDetectionWithEvidence(Long detectionId, Long userId) {
        SubscriptionDetection d = getOwned(detectionId, userId);
        return toDto(d, true);
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getSummary(Long userId) {
        Map<String, Long> out = new LinkedHashMap<>();
        out.put("pendingCount", detectionRepository.countByUserIdAndReviewStatus(userId, DetectionReviewStatus.PENDING));
        out.put("confirmedCount", detectionRepository.countByUserIdAndReviewStatus(userId, DetectionReviewStatus.CONFIRMED));
        out.put("ignoredCount", detectionRepository.countByUserIdAndReviewStatus(userId, DetectionReviewStatus.IGNORED));
        return out;
    }

    @Transactional
    public Map<String, Object> updateDetection(Long detectionId, Long userId, Map<String, Object> updates) {
        SubscriptionDetection d = getOwned(detectionId, userId);
        if (d.getReviewStatus() == DetectionReviewStatus.CONFIRMED) {
            throw new IllegalStateException("Cannot edit a detection that has already been confirmed.");
        }
        if (updates.get("merchantName") instanceof String s && !s.isBlank()) {
            d.setMerchantName(s.trim());
        }
        if (updates.containsKey("detectedAmount") && updates.get("detectedAmount") != null) {
            BigDecimal amt = new BigDecimal(String.valueOf(updates.get("detectedAmount")));
            if (amt.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Amount must be greater than zero");
            }
            d.setDetectedAmount(amt);
        }
        if (updates.get("currency") instanceof String c && !c.isBlank()) {
            d.setCurrency(c.trim().toUpperCase(Locale.ROOT));
        }
        if (updates.get("billingCycle") instanceof String bc && !bc.isBlank()) {
            d.setBillingCycle(BillingCycle.valueOf(bc.trim().toUpperCase(Locale.ROOT)));
        }
        if (updates.get("nextPaymentDate") instanceof String nd && !nd.isBlank()) {
            d.setNextPaymentDate(LocalDate.parse(nd.trim()));
        }
        return toDto(detectionRepository.save(d), true);
    }

    @Transactional
    public Map<String, Object> ignoreDetection(Long detectionId, Long userId) {
        SubscriptionDetection d = getOwned(detectionId, userId);
        if (d.getReviewStatus() == DetectionReviewStatus.CONFIRMED) {
            throw new IllegalStateException("Cannot ignore an already confirmed detection.");
        }
        d.setReviewStatus(DetectionReviewStatus.IGNORED);
        return toDto(detectionRepository.save(d), false);
    }

    /**
     * Confirms a detection and creates a real Autopay subscription after checking for duplicates.
     */
    @Transactional
    public Map<String, Object> confirmDetection(Long detectionId, Long userId, Map<String, Object> overrides) {
        SubscriptionDetection d = getOwned(detectionId, userId);
        if (d.getReviewStatus() == DetectionReviewStatus.CONFIRMED) {
            throw new IllegalStateException("This detection has already been confirmed.");
        }

        String merchant = getStr(overrides, "merchantName", d.getMerchantName());
        BigDecimal amount = getDecimal(overrides, "amount", d.getDetectedAmount());
        String currency = getStr(overrides, "currency", d.getCurrency() != null ? d.getCurrency() : "INR");
        BillingCycle cycle = getCycle(overrides, "billingCycle", d.getBillingCycle() != null ? d.getBillingCycle() : BillingCycle.MONTHLY);
        LocalDate nextDate = getDate(overrides, "nextPaymentDate",
                d.getNextPaymentDate() != null ? d.getNextPaymentDate() : LocalDate.now().plusMonths(1));
        String paymentMethod = getStr(overrides, "paymentMethod", "Credit Card");
        String category = getStr(overrides, "category", "Other");
        boolean forceCreate = overrides != null && Boolean.TRUE.equals(overrides.get("forceCreate"));

        if (merchant == null || merchant.isBlank()) {
            throw new IllegalArgumentException("Merchant name is required to confirm subscription");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("A valid positive amount is required to confirm subscription");
        }

        // Prevent duplicate Autopay creation unless user explicitly forces creation
        if (!forceCreate) {
            List<Autopay> existing = autopayRepository.findByUserId(userId);
            String normMerchant = normalize(merchant);
            for (Autopay ap : existing) {
                if (ap.getStatus() == AutopayStatus.CANCELLED) continue;
                if (normalize(ap.getMerchantName()).equals(normMerchant)
                        && ap.getAmount() != null && ap.getAmount().compareTo(amount) == 0
                        && ap.getBillingCycle() == cycle) {
                    throw new DuplicateResourceException(
                            "A matching active/paused subscription already exists for " + ap.getMerchantName()
                                    + " (" + ap.getCurrency() + " " + ap.getAmount() + " / " + ap.getBillingCycle() + ").");
                }
            }
        }

        Autopay autopay = new Autopay();
        autopay.setMerchantName(merchant.trim());
        autopay.setCategory(category);
        autopay.setAmount(amount);
        autopay.setCurrency(currency.toUpperCase(Locale.ROOT));
        autopay.setBillingCycle(cycle);
        autopay.setStartDate(d.getPaymentDate() != null ? d.getPaymentDate() : LocalDate.now());
        autopay.setNextPaymentDate(nextDate);
        autopay.setLastPaymentDate(d.getPaymentDate());
        autopay.setPaymentMethod(paymentMethod);
        autopay.setStatus(AutopayStatus.ACTIVE);
        autopay.setNotes("Confirmed from Gmail detection #" + d.getId());

        Autopay saved = autopayService.addAutopay(userId, autopay);
        AutopayResponse autopayDto = autopayService.toEnrichedDto(saved);

        d.setReviewStatus(DetectionReviewStatus.CONFIRMED);
        d.setConfirmedAutopay(saved);
        detectionRepository.save(d);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("detection", toDto(d, false));
        result.put("subscription", autopayDto);
        return result;
    }

    private SubscriptionDetection getOwned(Long id, Long userId) {
        SubscriptionDetection d = detectionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Detection not found with id: " + id));
        if (d.getUser() == null || !d.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Detection does not belong to user id: " + userId);
        }
        return d;
    }

    private Map<String, Object> toDto(SubscriptionDetection d, boolean includeEvidence) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("merchantName", d.getMerchantName());
        m.put("detectedAmount", d.getDetectedAmount());
        m.put("currency", d.getCurrency());
        m.put("emailSubject", d.getEmailSubject());
        m.put("sender", d.getSender());
        m.put("receivedDate", d.getReceivedDate());
        m.put("paymentDate", d.getPaymentDate());
        m.put("billingCycle", d.getBillingCycle() != null ? d.getBillingCycle().name() : null);
        m.put("nextPaymentDate", d.getNextPaymentDate());
        m.put("trialExpiryDate", d.getTrialExpiryDate());
        m.put("previousAmount", d.getPreviousAmount());
        m.put("paymentIndicator", d.getPaymentIndicator());
        m.put("detectionType", d.getDetectionType() != null ? d.getDetectionType().name() : null);
        m.put("confidenceScore", d.getConfidenceScore());
        m.put("extractionStatus", d.getExtractionStatus());
        m.put("reviewStatus", d.getReviewStatus() != null ? d.getReviewStatus().name() : null);
        m.put("confirmedAutopayId", d.getConfirmedAutopay() != null ? d.getConfirmedAutopay().getId() : null);
        m.put("sourceMessageId", d.getSourceMessageId());
        m.put("detectedAt", d.getDetectedAt());

        if (includeEvidence) {
            List<SubscriptionEvidence> evList = evidenceRepository
                    .findByDetectionIdAndUserIdOrderByCreatedAtDescIdDesc(d.getId(), d.getUser().getId());
            m.put("evidence", evList.stream().map(e -> {
                Map<String, Object> em = new LinkedHashMap<>();
                em.put("id", e.getId());
                em.put("evidenceType", e.getEvidenceType());
                em.put("sourceMessageId", e.getSourceMessageId());
                em.put("sourceSender", e.getSourceSender());
                em.put("sourceSubject", e.getSourceSubject());
                em.put("sourceDate", e.getSourceDate());
                em.put("extractedSnippet", e.getExtractedSnippet());
                em.put("matchedRule", e.getMatchedRule());
                em.put("createdAt", e.getCreatedAt());
                return em;
            }).toList());
        }
        return m;
    }

    private String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private String getStr(Map<String, Object> map, String key, String fallback) {
        if (map != null && map.get(key) instanceof String s && !s.isBlank()) return s.trim();
        return fallback;
    }

    private BigDecimal getDecimal(Map<String, Object> map, String key, BigDecimal fallback) {
        if (map != null && map.get(key) != null && !String.valueOf(map.get(key)).isBlank()) {
            return new BigDecimal(String.valueOf(map.get(key)));
        }
        return fallback;
    }

    private BillingCycle getCycle(Map<String, Object> map, String key, BillingCycle fallback) {
        if (map != null && map.get(key) instanceof String s && !s.isBlank()) {
            return BillingCycle.valueOf(s.trim().toUpperCase(Locale.ROOT));
        }
        return fallback;
    }

    private LocalDate getDate(Map<String, Object> map, String key, LocalDate fallback) {
        if (map != null && map.get(key) instanceof String s && !s.isBlank()) {
            return LocalDate.parse(s.trim());
        }
        return fallback;
    }
}
