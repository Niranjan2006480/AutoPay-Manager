package com.autopaymanager.controller;

import com.autopaymanager.dto.request.LoginRequest;
import com.autopaymanager.dto.request.RegisterRequest;
import com.autopaymanager.dto.response.AuthResponse;
import com.autopaymanager.dto.response.CsrfTokenResponse;
import com.autopaymanager.dto.response.UserResponse;
import com.autopaymanager.entity.User;
import com.autopaymanager.exception.InvalidCredentialsException;
import com.autopaymanager.service.RestAuthSessionService;
import com.autopaymanager.service.RestCsrfService;
import com.autopaymanager.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller handling CSRF token issuance, user registration, login, and logout.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final RestAuthSessionService restAuthSessionService;
    private final RestCsrfService restCsrfService;

    public AuthController(UserService userService,
                          RestAuthSessionService restAuthSessionService,
                          RestCsrfService restCsrfService) {
        this.userService = userService;
        this.restAuthSessionService = restAuthSessionService;
        this.restCsrfService = restCsrfService;
    }

    /**
     * Issues or returns the session-bound CSRF token required for state-changing /api/** requests.
     */
    @GetMapping("/csrf")
    public ResponseEntity<CsrfTokenResponse> getCsrfToken(HttpServletRequest httpRequest) {
        String csrfToken = restCsrfService.getOrCreateToken(httpRequest);
        return ResponseEntity.ok(new CsrfTokenResponse(csrfToken, RestCsrfService.CSRF_HEADER_NAME));
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request,
                                                 HttpServletRequest httpRequest) {
        User newUser = new User();
        newUser.setFullName(request.getFullName().trim());
        newUser.setEmail(request.getEmail().trim().toLowerCase());

        User savedUser = userService.registerUser(newUser, request.getPassword());
        String rotatedCsrfToken = restAuthSessionService.loginUser(httpRequest, savedUser.getId());

        AuthResponse response = new AuthResponse(
                "Registration successful",
                UserResponse.fromEntity(savedUser),
                rotatedCsrfToken
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest) {
        User authenticatedUser = userService.authenticateUser(request.getEmail(), request.getPassword())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        String rotatedCsrfToken = restAuthSessionService.loginUser(httpRequest, authenticatedUser.getId());

        AuthResponse response = new AuthResponse(
                "Login successful",
                UserResponse.fromEntity(authenticatedUser),
                rotatedCsrfToken
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest httpRequest) {
        restAuthSessionService.logout(httpRequest);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }
}
