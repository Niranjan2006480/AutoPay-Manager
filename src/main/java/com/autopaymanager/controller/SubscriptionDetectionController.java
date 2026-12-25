package com.autopaymanager.controller;

import com.autopaymanager.entity.DetectionReviewStatus;
import com.autopaymanager.service.RestAuthSessionService;
import com.autopaymanager.service.SubscriptionDetectionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/discovery")
public class SubscriptionDetectionController {

    private final SubscriptionDetectionService detectionService;
    private final RestAuthSessionService restAuthSessionService;

    public SubscriptionDetectionController(SubscriptionDetectionService detectionService,
                                           RestAuthSessionService restAuthSessionService) {
        this.detectionService = detectionService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping("/detections")
    public ResponseEntity<List<Map<String, Object>>> listDetections(
            @RequestParam(required = false) DetectionReviewStatus status,
            @RequestParam(required = false) String q,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(detectionService.listDetections(userId, status, q));
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Long>> getSummary(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(detectionService.getSummary(userId));
    }

    @GetMapping("/detections/{id}")
    public ResponseEntity<Map<String, Object>> getDetection(
            @PathVariable("id") Long id,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(detectionService.getDetectionWithEvidence(id, userId));
    }

    @PutMapping("/detections/{id}")
    public ResponseEntity<Map<String, Object>> editDetection(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> updates,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(detectionService.updateDetection(id, userId, updates));
    }

    @PostMapping("/detections/{id}/confirm")
    public ResponseEntity<Map<String, Object>> confirmDetection(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> overrides,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(detectionService.confirmDetection(id, userId, overrides));
    }

    @PostMapping("/detections/{id}/ignore")
    public ResponseEntity<Map<String, Object>> ignoreDetection(
            @PathVariable("id") Long id,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(detectionService.ignoreDetection(id, userId));
    }
}
