package com.autopaymanager;

import com.autopaymanager.config.CorsConfig;
import com.autopaymanager.config.ProductionSecurityConfig;
import com.autopaymanager.service.RestAuthSessionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

/**
 * Live Tomcat & Security Regression Suite for the modernized React + Spring Boot application.
 * Verifies session fixation rotation, HttpSession lifecycle destruction, logout revocation,
 * SPA route forwarding, Transaction POST/GET with Rule #11 (lastPaymentDate only),
 * and ProductionSecurityConfig fail-fast checks against autopay_manager_test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class Stage5RestSessionSecurityTest {

    @TestConfiguration
    static class SessionTrackerConfig {
        @Bean
        SessionLifecycleRecorder sessionLifecycleRecorder() {
            return new SessionLifecycleRecorder();
        }
    }

    static class SessionLifecycleRecorder implements HttpSessionListener {
        private final Set<String> destroyedSessionIds = ConcurrentHashMap.newKeySet();

        @Override
        public void sessionDestroyed(HttpSessionEvent se) {
            destroyedSessionIds.add(se.getSession().getId());
        }

        void clear() {
            destroyedSessionIds.clear();
        }

        boolean wasDestroyed(String sessionId) {
            return destroyedSessionIds.contains(sessionId);
        }
    }

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SessionLifecycleRecorder sessionTracker;

    @Autowired
    private RestAuthSessionService restAuthSessionService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @BeforeEach
    void resetTracker() {
        sessionTracker.clear();
    }

    private String baseUrl(String path) {
        return "http://localhost:" + port + path;
    }

    private static String extractJSessionIdValue(HttpResponse<?> response) {
        for (String header : response.headers().allValues("Set-Cookie")) {
            if (header.startsWith("JSESSIONID=")) {
                return header.split(";", 2)[0].substring("JSESSIONID=".length());
            }
        }
        return null;
    }

    @Test
    public void testLiveTomcatLoginRotationLogoutAndTransactionFlow() throws Exception {
        long ts = System.currentTimeMillis();
        String email = "stage5_rest_" + ts + "@example.com";
        String password = "Password@123";

        // 1. Anonymous CSRF bootstrap creates initial Tomcat session
        HttpResponse<String> csrfResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl("/api/auth/csrf"))).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, csrfResp.statusCode());
        String anonSessionId = extractJSessionIdValue(csrfResp);
        String anonCsrf = objectMapper.readTree(csrfResp.body()).get("csrfToken").asText();
        Assertions.assertNotNull(anonSessionId);

        // 2. Register user -> old session destroyed, JSESSIONID & CSRF rotated
        HttpResponse<String> regResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/register")))
                        .header("Content-Type", "application/json")
                        .header("Cookie", "JSESSIONID=" + anonSessionId)
                        .header("X-CSRF-TOKEN", anonCsrf)
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(
                                Map.of("fullName", "Stage Five User", "email", email, "password", password))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(201, regResp.statusCode());
        String authSessionId = extractJSessionIdValue(regResp);
        String authCsrf = objectMapper.readTree(regResp.body()).get("csrfToken").asText();
        Assertions.assertNotNull(authSessionId);
        Assertions.assertNotEquals(anonSessionId, authSessionId);
        Assertions.assertNotEquals(anonCsrf, authCsrf);
        Assertions.assertTrue(sessionTracker.wasDestroyed(anonSessionId), "Old anonymous session must be destroyed");

        // 3. Create autopay and record SUCCESSFUL payment via POST /api/transactions
        LocalDate nextPayment = LocalDate.now().plusDays(12);
        HttpResponse<String> apResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .header("Content-Type", "application/json")
                        .header("Cookie", "JSESSIONID=" + authSessionId)
                        .header("X-CSRF-TOKEN", authCsrf)
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of(
                                "merchantName", "Tata Play Fiber",
                                "amount", 1199.00,
                                "billingCycle", "MONTHLY",
                                "nextPaymentDate", nextPayment.toString(),
                                "paymentMethod", "UPI"
                        ))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(201, apResp.statusCode());
        Long autopayId = objectMapper.readTree(apResp.body()).get("id").asLong();

        LocalDate paidDate = LocalDate.now();
        HttpResponse<String> txResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/transactions")))
                        .header("Content-Type", "application/json")
                        .header("Cookie", "JSESSIONID=" + authSessionId)
                        .header("X-CSRF-TOKEN", authCsrf)
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of(
                                "autopayId", autopayId,
                                "amount", 1199.00,
                                "transactionDate", paidDate.toString(),
                                "transactionStatus", "SUCCESSFUL",
                                "transactionReference", "TXN-5R-" + ts
                        ))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(201, txResp.statusCode());

        // Confirm lastPaymentDate updated and nextPaymentDate remained untouched
        HttpResponse<String> apAfterPay = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays/" + autopayId)))
                        .header("Cookie", "JSESSIONID=" + authSessionId)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        JsonNode apJson = objectMapper.readTree(apAfterPay.body());
        Assertions.assertEquals(paidDate.toString(), apJson.get("lastPaymentDate").asText());
        Assertions.assertEquals(nextPayment.toString(), apJson.get("nextPaymentDate").asText());

        // 4. Logout invalidates Tomcat HttpSession & revokes CSRF
        HttpResponse<String> logoutResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/logout")))
                        .header("Cookie", "JSESSIONID=" + authSessionId)
                        .header("X-CSRF-TOKEN", authCsrf)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, logoutResp.statusCode());
        Assertions.assertTrue(sessionTracker.wasDestroyed(authSessionId), "Authenticated session must be destroyed on logout");

        HttpResponse<String> meAfterLogout = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/users/me")))
                        .header("Cookie", "JSESSIONID=" + authSessionId)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(401, meAfterLogout.statusCode());

        // 5. React SPA routes serve built index.html cleanly
        for (String spaRoute : List.of("/", "/login", "/autopays", "/transactions", "/reminders", "/profile")) {
            HttpResponse<String> spaResp = httpClient.send(
                    HttpRequest.newBuilder().uri(URI.create(baseUrl(spaRoute))).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            Assertions.assertEquals(200, spaResp.statusCode(), "Expected HTTP 200 for SPA route " + spaRoute);
            Assertions.assertTrue(spaResp.body().contains("<div id=\"root\"></div>"));
        }
    }

    @Test
    public void testRepeatedLogoutAndSessionIsolation() {
        MockHttpServletRequest reqA = new MockHttpServletRequest();
        restAuthSessionService.loginUser(reqA, 101L);
        MockHttpSession sessionA = (MockHttpSession) reqA.getSession(false);

        MockHttpServletRequest reqB = new MockHttpServletRequest();
        restAuthSessionService.loginUser(reqB, 202L);
        MockHttpSession sessionB = (MockHttpSession) reqB.getSession(false);

        restAuthSessionService.logout(reqA);
        restAuthSessionService.logout(reqA); // idempotent repeated logout

        Assertions.assertTrue(sessionA.isInvalid());
        Assertions.assertFalse(sessionB.isInvalid(), "Logging out user A must not affect user B session");
        Assertions.assertEquals(202L, restAuthSessionService.getRequiredAuthenticatedUserId(reqB));
    }

    @Test
    public void testProductionConfigRejectsMissingOrInsecureSameSiteAndTrackingModes() {
        WebApplicationContextRunner runner = new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(PropertyPlaceholderAutoConfiguration.class))
                .withUserConfiguration(ProdValidationSlice.class);

        String baseUrl = "jdbc:mysql://prod-db.example.test:3306/autopay_manager?sslMode=VERIFY_IDENTITY&serverTimezone=UTC";

        runner.withPropertyValues(
                "spring.profiles.active=prod",
                "spring.datasource.url=" + baseUrl,
                "spring.datasource.username=prod_user",
                "spring.datasource.password=prod_pass",
                "spring.jpa.hibernate.ddl-auto=validate",
                "server.servlet.session.cookie.secure=true",
                "server.servlet.session.cookie.http-only=true",
                "server.servlet.session.cookie.same-site=lax",
                "server.servlet.session.tracking-modes=cookie",
                "app.cors.allowed-origins=https://app.example.test"
        ).run(ctx -> Assertions.assertNull(ctx.getStartupFailure()));

        runner.withPropertyValues(
                "spring.profiles.active=prod",
                "spring.datasource.url=" + baseUrl,
                "spring.datasource.username=prod_user",
                "spring.datasource.password=prod_pass",
                "spring.jpa.hibernate.ddl-auto=validate",
                "server.servlet.session.cookie.secure=true",
                "server.servlet.session.cookie.http-only=true",
                "server.servlet.session.cookie.same-site=none",
                "server.servlet.session.tracking-modes=cookie",
                "app.cors.allowed-origins=https://app.example.test"
        ).run(ctx -> Assertions.assertNotNull(ctx.getStartupFailure()));

        runner.withPropertyValues(
                "spring.profiles.active=prod",
                "spring.datasource.url=" + baseUrl,
                "spring.datasource.username=prod_user",
                "spring.datasource.password=prod_pass",
                "spring.jpa.hibernate.ddl-auto=validate",
                "server.servlet.session.cookie.secure=true",
                "server.servlet.session.cookie.http-only=true",
                "server.servlet.session.cookie.same-site=lax",
                "server.servlet.session.tracking-modes=cookie,url",
                "app.cors.allowed-origins=https://app.example.test"
        ).run(ctx -> Assertions.assertNotNull(ctx.getStartupFailure()));
    }

    @Import({CorsConfig.class, ProductionSecurityConfig.class})
    private static class ProdValidationSlice {
    }
}
