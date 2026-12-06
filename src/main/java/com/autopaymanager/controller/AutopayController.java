package com.autopaymanager.controller;

import com.autopaymanager.dto.request.CreateAutopayRequest;
import com.autopaymanager.dto.request.UpdateAutopayRequest;
import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.dto.response.AutopaySummaryResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.service.AutopayService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for managing recurring autopay subscriptions and dashboard summaries.
 */
@RestController
@RequestMapping("/api/autopays")
public class AutopayController {

    private final AutopayService autopayService;
    private final RestAuthSessionService restAuthSessionService;

    public AutopayController(AutopayService autopayService, RestAuthSessionService restAuthSessionService) {
        this.autopayService = autopayService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @PostMapping
    public ResponseEntity<AutopayResponse> createAutopay(@Valid @RequestBody CreateAutopayRequest request,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);

        Autopay autopay = new Autopay();
        autopay.setMerchantName(request.getMerchantName().trim());
        autopay.setAmount(request.getAmount());
        autopay.setBillingCycle(request.getBillingCycle());
        autopay.setNextPaymentDate(request.getNextPaymentDate());
        autopay.setLastPaymentDate(request.getLastPaymentDate());
        autopay.setPaymentMethod(request.getPaymentMethod().trim());
        autopay.setStatus(AutopayStatus.ACTIVE);

        AutopayResponse created = autopayService.addAutopayDto(userId, autopay);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<AutopayResponse>> getAllAutopays(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(autopayService.getAutopaysForUserDto(userId));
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

    @PutMapping("/{id}")
    public ResponseEntity<AutopayResponse> updateAutopay(@PathVariable("id") Long id,
                                                         @Valid @RequestBody UpdateAutopayRequest request,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);

        Autopay updatedData = new Autopay();
        updatedData.setMerchantName(request.getMerchantName().trim());
        updatedData.setAmount(request.getAmount());
        updatedData.setBillingCycle(request.getBillingCycle());
        updatedData.setNextPaymentDate(request.getNextPaymentDate());
        updatedData.setPaymentMethod(request.getPaymentMethod().trim());

        return ResponseEntity.ok(autopayService.updateAutopayDto(id, userId, updatedData));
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
