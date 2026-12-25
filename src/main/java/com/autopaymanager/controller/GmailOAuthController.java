package com.autopaymanager.controller;

import com.autopaymanager.service.GmailOAuthService;
import com.autopaymanager.service.GmailSyncService;
import com.autopaymanager.service.RestAuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for the independent Gmail OAuth flow (gmail.readonly scope only).
 * Every endpoint enforces authenticated session ownership; state-changing POSTs enforce CSRF.
 */
@RestController
@RequestMapping("/api/integrations/gmail")
public class GmailOAuthController {

    private final GmailOAuthService gmailOAuthService;
    private final GmailSyncService gmailSyncService;
    private final RestAuthSessionService restAuthSessionService;

    public GmailOAuthController(GmailOAuthService gmailOAuthService,
                                GmailSyncService gmailSyncService,
                                RestAuthSessionService restAuthSessionService) {
        this.gmailOAuthService = gmailOAuthService;
        this.gmailSyncService = gmailSyncService;
        this.restAuthSessionService = restAuthSessionService;
    }

    @GetMapping("/connect")
    public ResponseEntity<Map<String, String>> connect(
            @RequestParam(defaultValue = "false") boolean redirect,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) throws IOException {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        Map<String, String> authInfo = gmailOAuthService.buildAuthorizationUrl(httpRequest, userId);
        if (redirect) {
            httpResponse.sendRedirect(authInfo.get("authorizationUrl"));
            return null;
        }
        return ResponseEntity.ok(authInfo);
    }

    @GetMapping("/callback")
    public void callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) throws IOException {
        String frontendBase = gmailOAuthService.getFrontendRedirectBase();
        try {
            Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
            gmailOAuthService.handleCallback(httpRequest, userId, code, state, error);
            httpResponse.sendRedirect(frontendBase + "/settings?gmail=connected");
        } catch (Exception ex) {
            String reason = URLEncoder.encode(
                    ex.getMessage() != null ? ex.getMessage() : "oauth_failed",
                    StandardCharsets.UTF_8);
            httpResponse.sendRedirect(frontendBase + "/settings?gmail=error&reason=" + reason);
        }
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(gmailOAuthService.getStatus(userId));
    }

    @PostMapping("/sync")
    public ResponseEntity<Map<String, Object>> sync(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        Integer daysBack = null;
        if (body != null && body.get("daysBack") != null) {
            daysBack = Integer.parseInt(String.valueOf(body.get("daysBack")));
        }
        return ResponseEntity.ok(gmailSyncService.syncForUser(userId, "MANUAL", daysBack));
    }

    @PostMapping("/disconnect")
    public ResponseEntity<Map<String, Object>> disconnect(
            @RequestParam(defaultValue = "false") boolean deleteDetections,
            HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(gmailOAuthService.disconnect(userId, deleteDetections));
    }

    @GetMapping("/history")
    public ResponseEntity<List<Map<String, Object>>> history(HttpServletRequest httpRequest) {
        Long userId = restAuthSessionService.getRequiredAuthenticatedUserId(httpRequest);
        return ResponseEntity.ok(gmailOAuthService.getSyncHistory(userId));
    }
}
