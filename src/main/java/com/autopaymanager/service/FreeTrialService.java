package com.autopaymanager.service;

import com.autopaymanager.dto.request.FreeTrialRequest;
import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.dto.response.FreeTrialResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.FreeTrial;
import com.autopaymanager.entity.TrialStatus;
import com.autopaymanager.entity.User;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.FreeTrialRepository;
import com.autopaymanager.repository.UserRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service managing free trial tracking, automatic expiry calculation,
 * honest status transitions (never claims automatic merchant cancellation),
 * and conversion of a trial into a paid Autopay subscription.
 */
@Service
public class FreeTrialService {

    private final FreeTrialRepository freeTrialRepository;
    private final UserRepository userRepository;
    private final BillingCalculationService billingCalculationService;
    private final AutopayService autopayService;

    public FreeTrialService(FreeTrialRepository freeTrialRepository,
                            UserRepository userRepository,
                            BillingCalculationService billingCalculationService,
                            AutopayService autopayService) {
        this.freeTrialRepository = freeTrialRepository;
        this.userRepository = userRepository;
        this.billingCalculationService = billingCalculationService;
        this.autopayService = autopayService;
    }

    @Transactional
    public FreeTrialResponse createTrial(Long userId, FreeTrialRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        LocalDate expiry = billingCalculationService.calculateTrialExpiryDate(
                request.getTrialStartDate(), request.getTrialExpiryDate(), request.getDurationDays());
        if (request.getBillingCycle() == BillingCycle.CUSTOM) {
            billingCalculationService.validateCustomInterval(request.getCustomIntervalDays());
        }

        FreeTrial trial = new FreeTrial();
        trial.setUser(user);
        applyRequest(trial, request, expiry);
        trial.setStatus(expiry.isBefore(LocalDate.now()) ? TrialStatus.EXPIRED : TrialStatus.ACTIVE);

        return FreeTrialResponse.fromEntity(freeTrialRepository.save(trial));
    }

    @Transactional(readOnly = true)
    public List<FreeTrialResponse> getTrialsForUser(Long userId, TrialStatus statusFilter) {
        List<FreeTrial> list = (statusFilter != null)
                ? freeTrialRepository.findByUserIdAndStatusOrderByTrialExpiryDateAsc(userId, statusFilter)
                : freeTrialRepository.findByUserIdOrderByTrialExpiryDateAscIdDesc(userId);
        List<FreeTrialResponse> out = new ArrayList<>();
        for (FreeTrial t : list) {
            out.add(FreeTrialResponse.fromEntity(t));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public FreeTrialResponse getTrialById(Long trialId, Long userId) {
        return FreeTrialResponse.fromEntity(getOwnedTrial(trialId, userId));
    }

    @Transactional
    public FreeTrialResponse updateTrial(Long trialId, Long userId, FreeTrialRequest request) {
        FreeTrial trial = getOwnedTrial(trialId, userId);
        if (trial.getStatus() == TrialStatus.CONVERTED) {
            throw new IllegalStateException("Cannot edit a trial that has already been converted to a subscription");
        }
        LocalDate expiry = billingCalculationService.calculateTrialExpiryDate(
                request.getTrialStartDate(), request.getTrialExpiryDate(), request.getDurationDays());
        if (request.getBillingCycle() == BillingCycle.CUSTOM) {
            billingCalculationService.validateCustomInterval(request.getCustomIntervalDays());
        }
        applyRequest(trial, request, expiry);
        return FreeTrialResponse.fromEntity(freeTrialRepository.save(trial));
    }

    @Transactional
    public FreeTrialResponse markExpired(Long trialId, Long userId) {
        FreeTrial trial = getOwnedTrial(trialId, userId);
        if (trial.getStatus() == TrialStatus.CONVERTED) {
            throw new IllegalStateException("Converted trial cannot be marked as expired");
        }
        trial.setStatus(TrialStatus.EXPIRED);
        return FreeTrialResponse.fromEntity(freeTrialRepository.save(trial));
    }

    @Transactional
    public FreeTrialResponse cancelTrial(Long trialId, Long userId) {
        FreeTrial trial = getOwnedTrial(trialId, userId);
        if (trial.getStatus() == TrialStatus.CONVERTED) {
            throw new IllegalStateException("Converted trial cannot be cancelled here; cancel the linked subscription instead");
        }
        trial.setStatus(TrialStatus.CANCELLED);
        return FreeTrialResponse.fromEntity(freeTrialRepository.save(trial));
    }

    /**
     * Converts an ACTIVE or EXPIRED free trial into a tracked paid Autopay subscription.
     */
    @Transactional
    public AutopayResponse convertTrialToSubscription(Long trialId, Long userId) {
        FreeTrial trial = getOwnedTrial(trialId, userId);
        if (trial.getStatus() == TrialStatus.CONVERTED) {
            throw new IllegalStateException("Trial has already been converted to a subscription");
        }
        if (trial.getStatus() == TrialStatus.CANCELLED) {
            throw new IllegalStateException("Cancelled trial cannot be converted to a subscription");
        }

        Autopay autopay = new Autopay();
        autopay.setMerchantName(trial.getMerchantName());
        autopay.setDescription(trial.getDescription());
        autopay.setCategory(trial.getCategory() != null ? trial.getCategory() : "Other");
        autopay.setAmount(trial.getFirstPaidAmount());
        autopay.setCurrency(trial.getCurrency() != null ? trial.getCurrency() : "INR");
        autopay.setBillingCycle(trial.getBillingCycle());
        autopay.setCustomIntervalDays(trial.getCustomIntervalDays());
        autopay.setStartDate(trial.getTrialExpiryDate());
        autopay.setNextPaymentDate(trial.getTrialExpiryDate());
        autopay.setPaymentMethod(trial.getPaymentMethod());
        autopay.setStatus(AutopayStatus.ACTIVE);
        autopay.setNotes(trial.getNotes() != null && !trial.getNotes().isBlank()
                ? trial.getNotes() + " (Converted from free trial #" + trial.getId() + ")"
                : "Converted from free trial #" + trial.getId());

        Autopay savedAutopay = autopayService.addAutopay(userId, autopay);

        trial.setStatus(TrialStatus.CONVERTED);
        trial.setConvertedAutopay(savedAutopay);
        freeTrialRepository.save(trial);

        return autopayService.toEnrichedDto(savedAutopay);
    }

    private void applyRequest(FreeTrial trial, FreeTrialRequest request, LocalDate expiry) {
        trial.setMerchantName(request.getMerchantName().trim());
        trial.setDescription(request.getDescription() != null && !request.getDescription().isBlank()
                ? request.getDescription().trim() : null);
        trial.setCategory(request.getCategory() != null && !request.getCategory().isBlank()
                ? request.getCategory().trim() : "Other");
        trial.setTrialStartDate(request.getTrialStartDate());
        trial.setTrialExpiryDate(expiry);
        trial.setDurationDays((int) ChronoUnit.DAYS.between(request.getTrialStartDate(), expiry));
        trial.setFirstPaidAmount(request.getFirstPaidAmount());
        trial.setCurrency(request.getCurrency() != null && !request.getCurrency().isBlank()
                ? request.getCurrency().trim().toUpperCase() : "INR");
        trial.setBillingCycle(request.getBillingCycle());
        trial.setCustomIntervalDays(request.getBillingCycle() == BillingCycle.CUSTOM
                ? request.getCustomIntervalDays() : null);
        trial.setPaymentMethod(request.getPaymentMethod().trim());
        trial.setNotes(request.getNotes() != null && !request.getNotes().isBlank()
                ? request.getNotes().trim() : null);
    }

    private FreeTrial getOwnedTrial(Long trialId, Long userId) {
        FreeTrial trial = freeTrialRepository.findById(trialId)
                .orElseThrow(() -> new ResourceNotFoundException("Free trial not found with id: " + trialId));
        if (trial.getUser() == null || !trial.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Free trial does not belong to user id: " + userId);
        }
        return trial;
    }
}
