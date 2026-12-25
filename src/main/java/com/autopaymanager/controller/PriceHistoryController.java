package com.autopaymanager.controller;

import com.autopaymanager.dto.response.PriceHistoryResponse;
import com.autopaymanager.service.PriceHistoryService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/price-history")
public class PriceHistoryController {

    private final PriceHistoryService priceHistoryService;
    private final RestAuthSessionService restAuthSessionService;

    public PriceHistoryController(PriceHistoryService priceHistoryService,
                                  RestAuthSessionService restAuthSessionService) {
        this.priceHistoryService = priceHistoryService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping
    public ResponseEntity<List<PriceHistoryResponse>> getAllPriceHistory(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(priceHistoryService.getPriceHistoryForUser(userId));
    }
}
