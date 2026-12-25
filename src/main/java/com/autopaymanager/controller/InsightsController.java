package com.autopaymanager.controller;

import com.autopaymanager.dto.response.InsightResponse;
import com.autopaymanager.service.InsightsService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/insights")
public class InsightsController {

    private final InsightsService insightsService;
    private final RestAuthSessionService restAuthSessionService;

    public InsightsController(InsightsService insightsService,
                              RestAuthSessionService restAuthSessionService) {
        this.insightsService = insightsService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping
    public ResponseEntity<List<InsightResponse>> getInsights(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(insightsService.generateInsights(userId));
    }
}
