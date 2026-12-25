package com.autopaymanager.controller;

import com.autopaymanager.dto.request.FreeTrialRequest;
import com.autopaymanager.dto.response.AutopayResponse;
import com.autopaymanager.dto.response.FreeTrialResponse;
import com.autopaymanager.entity.TrialStatus;
import com.autopaymanager.service.FreeTrialService;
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

@RestController
@RequestMapping("/api/trials")
public class FreeTrialController {

    private final FreeTrialService freeTrialService;
    private final RestAuthSessionService restAuthSessionService;

    public FreeTrialController(FreeTrialService freeTrialService,
                               RestAuthSessionService restAuthSessionService) {
        this.freeTrialService = freeTrialService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping
    public ResponseEntity<List<FreeTrialResponse>> getTrials(
            @RequestParam(required = false) TrialStatus status,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(freeTrialService.getTrialsForUser(userId, status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FreeTrialResponse> getTrial(@PathVariable("id") Long id,
                                                      HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(freeTrialService.getTrialById(id, userId));
    }

    @PostMapping
    public ResponseEntity<FreeTrialResponse> createTrial(@Valid @RequestBody FreeTrialRequest request,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(freeTrialService.createTrial(userId, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<FreeTrialResponse> updateTrial(@PathVariable("id") Long id,
                                                         @Valid @RequestBody FreeTrialRequest request,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(freeTrialService.updateTrial(id, userId, request));
    }

    @PatchMapping("/{id}/expire")
    public ResponseEntity<FreeTrialResponse> markExpired(@PathVariable("id") Long id,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(freeTrialService.markExpired(id, userId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<FreeTrialResponse> cancelTrial(@PathVariable("id") Long id,
                                                         HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(freeTrialService.cancelTrial(id, userId));
    }

    @PostMapping("/{id}/convert")
    public ResponseEntity<AutopayResponse> convertTrial(@PathVariable("id") Long id,
                                                        HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(freeTrialService.convertTrialToSubscription(id, userId));
    }
}
