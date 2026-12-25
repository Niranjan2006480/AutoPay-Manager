package com.autopaymanager.controller;

import com.autopaymanager.dto.response.CalendarEventResponse;
import com.autopaymanager.dto.response.DashboardAnalyticsResponse;
import com.autopaymanager.service.AnalyticsService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final RestAuthSessionService restAuthSessionService;

    public AnalyticsController(AnalyticsService analyticsService,
                               RestAuthSessionService restAuthSessionService) {
        this.analyticsService = analyticsService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardAnalyticsResponse> getDashboard(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(analyticsService.getDashboardAnalytics(userId));
    }

    @GetMapping("/calendar")
    public ResponseEntity<List<CalendarEventResponse>> getCalendar(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        LocalDate now = LocalDate.now();
        int targetYear = (year != null && year >= 2000 && year <= 2100) ? year : now.getYear();
        int targetMonth = (month != null && month >= 1 && month <= 12) ? month : now.getMonthValue();
        return ResponseEntity.ok(analyticsService.getCalendarEvents(userId, targetYear, targetMonth));
    }
}
