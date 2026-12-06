package com.autopaymanager.controller;

import com.autopaymanager.dto.response.ReminderResponse;
import com.autopaymanager.service.ReminderService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for viewing and managing payment reminders owned by the authenticated user.
 */
@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService reminderService;
    private final RestAuthSessionService restAuthSessionService;

    public ReminderController(ReminderService reminderService, RestAuthSessionService restAuthSessionService) {
        this.reminderService = reminderService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping
    public ResponseEntity<List<ReminderResponse>> getAllReminders(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(reminderService.getRemindersForUserDto(userId));
    }

    @GetMapping("/autopay/{autopayId}")
    public ResponseEntity<List<ReminderResponse>> getRemindersByAutopay(
            @PathVariable("autopayId") Long autopayId,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(reminderService.getRemindersByAutopayIdForUserDto(autopayId, userId));
    }

    @PatchMapping("/{id}/sent")
    public ResponseEntity<ReminderResponse> markReminderAsSent(@PathVariable("id") Long id,
                                                               HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(reminderService.markReminderAsSentForUser(id, userId));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ReminderResponse> cancelReminder(@PathVariable("id") Long id,
                                                           HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(reminderService.cancelReminderForUser(id, userId));
    }
}
