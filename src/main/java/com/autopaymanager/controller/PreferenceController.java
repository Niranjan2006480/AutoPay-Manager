package com.autopaymanager.controller;

import com.autopaymanager.dto.request.UpdatePreferenceRequest;
import com.autopaymanager.dto.response.UserPreferenceResponse;
import com.autopaymanager.service.RestAuthSessionService;
import com.autopaymanager.service.UserPreferenceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/preferences")
public class PreferenceController {

    private final UserPreferenceService preferenceService;
    private final RestAuthSessionService restAuthSessionService;

    public PreferenceController(UserPreferenceService preferenceService,
                                RestAuthSessionService restAuthSessionService) {
        this.preferenceService = preferenceService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping
    public ResponseEntity<UserPreferenceResponse> getPreferences(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(preferenceService.getPreferenceDto(userId));
    }

    @PutMapping
    public ResponseEntity<UserPreferenceResponse> updatePreferences(
            @Valid @RequestBody UpdatePreferenceRequest request,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(preferenceService.updatePreference(userId, request));
    }
}
