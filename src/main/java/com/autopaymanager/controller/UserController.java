package com.autopaymanager.controller;

import com.autopaymanager.dto.request.ChangePasswordRequest;
import com.autopaymanager.dto.request.UpdateUserProfileRequest;
import com.autopaymanager.dto.response.UserResponse;
import com.autopaymanager.entity.User;
import com.autopaymanager.service.RestAuthSessionService;
import com.autopaymanager.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for retrieving and updating the authenticated user's profile.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final RestAuthSessionService restAuthSessionService;

    public UserController(UserService userService, RestAuthSessionService restAuthSessionService) {
        this.userService = userService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        User user = userService.getRequiredUserById(userId);
        return ResponseEntity.ok(UserResponse.fromEntity(user));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateCurrentUser(@Valid @RequestBody UpdateUserProfileRequest request,
                                                          HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        User updatedUser = userService.updateUserProfile(userId, request.getFullName());
        return ResponseEntity.ok(UserResponse.fromEntity(updatedUser));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                                              HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        userService.changePassword(userId, request.getCurrentPassword(), request.getNewPassword());
        return ResponseEntity.ok(Map.of("message", "Password changed successfully"));
    }
}
