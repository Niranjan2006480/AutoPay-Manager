package com.autopaymanager.controller;

import com.autopaymanager.dto.request.CreateAutopayRequest;
import com.autopaymanager.dto.request.UpdateAutopayRequest;
import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.dto.response.AutopaySummaryResponse;
import com.autopaymanager.dto.response.PageResponse;
import com.autopaymanager.dto.response.PriceHistoryResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.service.AutopayService;
import com.autopaymanager.service.PriceHistoryService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for managing recurring autopay subscriptions, search/filtering,
 * cycle advancement, price history, and dashboard summaries.
 */
@RestController
@RequestMapping("/api/autopays")
public class AutopayController {

    private final AutopayService autopayService;
    private final PriceHistoryService priceHistoryService;
    private final RestAuthSessionService restAuthSessionService;

    public AutopayController(AutopayService autopayService,
                             PriceHistoryService priceHistoryService,
                             RestAuthSessionService restAuthSessionService) {
        this.autopayService = autopayService;
        this.priceHistoryService = priceHistoryService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @PostMapping
    public ResponseEntity<AutopayResponse> createAutopay(@Valid @RequestBody CreateAutopayRequest request,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);

        Autopay autopay = new Autopay();
        autopay.setMerchantName(request.getMerchantName().trim());
        autopay.setDescription(request.getDescription() != null && !request.getDescription().isBlank()
                ? request.getDescription().trim() : null);
        autopay.setCategory(request.getCategory() != null && !request.getCategory().isBlank()
                ? request.getCategory().trim() : "Other");
        autopay.setAmount(request.getAmount());
        autopay.setCurrency(request.getCurrency() != null && !request.getCurrency().isBlank()
                ? request.getCurrency().trim().toUpperCase() : "INR");
        autopay.setBillingCycle(request.getBillingCycle());
        autopay.setCustomIntervalDays(request.getCustomIntervalDays());
        autopay.setStartDate(request.getStartDate());
        autopay.setNextPaymentDate(request.getNextPaymentDate());
        autopay.setLastPaymentDate(request.getLastPaymentDate());
        autopay.setPaymentMethod(request.getPaymentMethod().trim());
        autopay.setNotes(request.getNotes() != null && !request.getNotes().isBlank()
                ? request.getNotes().trim() : null);
        autopay.setStatus(AutopayStatus.ACTIVE);

        AutopayResponse created = autopayService.addAutopayDto(userId, autopay);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<AutopayResponse>> getAllAutopays(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.getAutopaysForUserDto(userId));
    }

    @GetMapping("/search")
    public ResponseEntity<PageResponse<AutopayResponse>> searchAutopays(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) AutopayStatus status,
            @RequestParam(defaultValue = "nextPaymentDate") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.searchAutopaysDto(userId, q, category, status, sortBy, sortDir, page, size));
    }

    @GetMapping("/summary")
    public ResponseEntity<AutopaySummaryResponse> getSummary(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.getAutopaySummary(userId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AutopayResponse> getAutopayById(@PathVariable("id") Long id,
                                                          HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.getAutopayByIdDto(id, userId));
    }

    @GetMapping("/{id}/price-history")
    public ResponseEntity<List<PriceHistoryResponse>> getPriceHistory(@PathVariable("id") Long id,
                                                                      HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(priceHistoryService.getPriceHistoryForAutopay(id, userId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AutopayResponse> updateAutopay(@PathVariable("id") Long id,
                                                         @Valid @RequestBody UpdateAutopayRequest request,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);

        Autopay updatedData = new Autopay();
        updatedData.setMerchantName(request.getMerchantName().trim());
        updatedData.setDescription(request.getDescription());
        updatedData.setCategory(request.getCategory());
        updatedData.setAmount(request.getAmount());
        updatedData.setCurrency(request.getCurrency());
        updatedData.setBillingCycle(request.getBillingCycle());
        updatedData.setCustomIntervalDays(request.getCustomIntervalDays());
        updatedData.setStartDate(request.getStartDate());
        updatedData.setNextPaymentDate(request.getNextPaymentDate());
        updatedData.setPaymentMethod(request.getPaymentMethod().trim());
        updatedData.setNotes(request.getNotes());

        return ResponseEntity.ok(autopayService.updateAutopayDto(
                id, userId, updatedData, request.getPriceEffectiveDate(), request.getChangeSource()));
    }

    @PostMapping("/{id}/advance-cycle")
    public ResponseEntity<AutopayResponse> advanceCycle(
            @PathVariable("id") Long id,
            @RequestParam(defaultValue = "false") boolean skipPastCycles,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.advanceCycleDto(id, userId, skipPastCycles));
    }

    @PatchMapping("/{id}/pause")
    public ResponseEntity<AutopayResponse> pauseAutopay(@PathVariable("id") Long id,
                                                        HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.pauseAutopayDto(id, userId));
    }

    @PatchMapping("/{id}/resume")
    public ResponseEntity<AutopayResponse> resumeAutopay(@PathVariable("id") Long id,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.resumeAutopayDto(id, userId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<AutopayResponse> cancelAutopay(@PathVariable("id") Long id,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.cancelAutopayDto(id, userId));
    }
}
