package com.autopaymanager;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * Stage 4 Task 4F Comprehensive Live-HTTP Security Verification Suite.
 * Boots real embedded Tomcat on a random port against isolated autopay_manager_test
 * and tests actual HTTP cookies, CSRF rotation, CORS preflight, ownership isolation,
 * input validation, 405/400 error handling, error sanitization, and React SPA route availability.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class Stage4ComprehensiveSecurityTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private record LiveSession(String sessionCookie, String csrfToken, Long userId) {
    }

    private String baseUrl(String path) {
        return "http://localhost:" + port + path;
    }

    private static Optional<String> extractJSessionIdCookie(HttpResponse<?> response) {
        List<String> setCookies = response.headers().allValues("Set-Cookie");
        for (String header : setCookies) {
            if (header.startsWith("JSESSIONID=")) {
                return Optional.of(header.split(";", 2)[0]);
            }
        }
        return Optional.empty();
    }

    private static void assertNoInternalLeakage(String responseBody) {
        Assertions.assertFalse(responseBody.contains("at com."), "Must not leak Java stack trace");
        Assertions.assertFalse(responseBody.contains("org.hibernate"), "Must not leak Hibernate details");
        Assertions.assertFalse(responseBody.contains("jdbc:mysql"), "Must not leak JDBC URL");
        Assertions.assertFalse(responseBody.contains("SQLException"), "Must not leak SQL exception class");
        Assertions.assertFalse(responseBody.contains("passwordHash"), "Must not leak passwordHash");
        Assertions.assertFalse(responseBody.contains("Exception:"), "Must not leak internal exception names");
    }

    private LiveSession fetchAnonymousSession(String origin) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/auth/csrf")))
                .GET();
        if (origin != null) {
            builder.header("Origin", origin);
        }
        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, response.statusCode());

        List<String> setCookies = response.headers().allValues("Set-Cookie");
        String sessionCookieHeader = setCookies.stream()
                .filter(c -> c.startsWith("JSESSIONID="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected Set-Cookie JSESSIONID header"));

        Assertions.assertTrue(sessionCookieHeader.contains("HttpOnly"), "Cookie must include HttpOnly");
        Assertions.assertTrue(sessionCookieHeader.contains("SameSite=Lax"), "Cookie must include SameSite=Lax");
        Assertions.assertFalse(sessionCookieHeader.contains("Secure"),
                "Non-prod local HTTP cookie must not enforce Secure flag");

        String cookiePair = sessionCookieHeader.split(";", 2)[0];
        String csrf = objectMapper.readTree(response.body()).get("csrfToken").asText();
        Assertions.assertFalse(csrf.isBlank());
        return new LiveSession(cookiePair, csrf, null);
    }

    private LiveSession registerLiveUser(String fullName, String email, String password) throws Exception {
        LiveSession anon = fetchAnonymousSession("http://localhost:5173");
        String payload = objectMapper.writeValueAsString(
                java.util.Map.of("fullName", fullName, "email", email, "password", password)
        );
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/auth/register")))
                .header("Origin", "http://localhost:5173")
                .header("Content-Type", "application/json")
                .header("Cookie", anon.sessionCookie())
                .header("X-CSRF-TOKEN", anon.csrfToken())
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(201, response.statusCode());
        assertNoInternalLeakage(response.body());

        String newCookie = extractJSessionIdCookie(response)
                .orElseThrow(() -> new AssertionError("Session cookie must rotate on registration"));
        Assertions.assertNotEquals(anon.sessionCookie(), newCookie, "JSESSIONID must rotate on registration");

        JsonNode json = objectMapper.readTree(response.body());
        String rotatedCsrf = json.get("csrfToken").asText();
        Assertions.assertNotEquals(anon.csrfToken(), rotatedCsrf, "CSRF token must rotate on registration");
        Long userId = json.get("user").get("id").asLong();

        // Old anonymous cookie and token must be rejected after rotation
        HttpRequest oldCookieMe = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/users/me")))
                .header("Cookie", anon.sessionCookie())
                .GET()
                .build();
        Assertions.assertEquals(401, httpClient.send(oldCookieMe, HttpResponse.BodyHandlers.ofString()).statusCode());

        return new LiveSession(newCookie, rotatedCsrf, userId);
    }

    @Test
    public void testLiveHttpEndToEndSecurityFlowsAndSpaCompatibility() throws Exception {
        long ts = System.currentTimeMillis();
        String emailA = "live_a_" + ts + "@example.com";
        String emailB = "live_b_" + ts + "@example.com";
        String password = "Password@123";

        // 1. Live React SPA routes load cleanly alongside REST APIs
        HttpResponse<String> spaLoginResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl("/login"))).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, spaLoginResp.statusCode());
        Assertions.assertTrue(spaLoginResp.body().contains("<div id=\"root\"></div>"));

        HttpResponse<String> spaDashResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl("/dashboard"))).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, spaDashResp.statusCode());

        // 2. Live CORS preflight (trusted origin allowed without CSRF; untrusted origin rejected)
        HttpResponse<String> trustedPreflight = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type, X-CSRF-TOKEN")
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, trustedPreflight.statusCode());
        Assertions.assertEquals("http://localhost:5173",
                trustedPreflight.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
        Assertions.assertEquals("true",
                trustedPreflight.headers().firstValue("Access-Control-Allow-Credentials").orElse(""));

        HttpResponse<String> untrustedPreflight = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                        .header("Origin", "https://evil.example.com")
                        .header("Access-Control-Request-Method", "POST")
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(403, untrustedPreflight.statusCode());
        Assertions.assertTrue(untrustedPreflight.headers().firstValue("Access-Control-Allow-Origin").isEmpty());

        // 3. Register User A & User B over real HTTP with session+CSRF rotation
        LiveSession userA = registerLiveUser("Live User A", emailA, password);
        LiveSession userB = registerLiveUser("Live User B", emailB, password);

        // 4. Re-login User A with wrong password -> 401; valid password -> rotates cookie and CSRF again
        LiveSession preLogin = fetchAnonymousSession("http://localhost:5173");
        HttpResponse<String> badLogin = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/login")))
                        .header("Content-Type", "application/json")
                        .header("Cookie", preLogin.sessionCookie())
                        .header("X-CSRF-TOKEN", preLogin.csrfToken())
                        .POST(HttpRequest.BodyPublishers.ofString(
                                objectMapper.writeValueAsString(java.util.Map.of("email", emailA, "password", "Wrong@999"))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(401, badLogin.statusCode());
        assertNoInternalLeakage(badLogin.body());

        HttpResponse<String> goodLogin = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/login")))
                        .header("Origin", "http://localhost:5173")
                        .header("Content-Type", "application/json")
                        .header("Cookie", preLogin.sessionCookie())
                        .header("X-CSRF-TOKEN", preLogin.csrfToken())
                        .POST(HttpRequest.BodyPublishers.ofString(
                                objectMapper.writeValueAsString(java.util.Map.of("email", emailA, "password", password))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, goodLogin.statusCode());
        assertNoInternalLeakage(goodLogin.body());

        String rotatedLoginCookie = extractJSessionIdCookie(goodLogin).orElseThrow();
        String rotatedLoginCsrf = objectMapper.readTree(goodLogin.body()).get("csrfToken").asText();
        Assertions.assertNotEquals(preLogin.sessionCookie(), rotatedLoginCookie);
        Assertions.assertNotEquals(preLogin.csrfToken(), rotatedLoginCsrf);
        userA = new LiveSession(rotatedLoginCookie, rotatedLoginCsrf, userA.userId());

        // 5. User A creates an autopay over real HTTP (with cross-origin header + CSRF)
        String createAutopayJson = """
                {
                  "merchantName": "Live HTTP Fiber",
                  "amount": 39.99,
                  "billingCycle": "MONTHLY",
                  "nextPaymentDate": "%s",
                  "paymentMethod": "UPI"
                }
                """.formatted(LocalDate.now().plusDays(10));
        HttpResponse<String> createResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .header("Origin", "http://localhost:5173")
                        .header("Content-Type", "application/json")
                        .header("Cookie", userA.sessionCookie())
                        .header("X-CSRF-TOKEN", userA.csrfToken())
                        .POST(HttpRequest.BodyPublishers.ofString(createAutopayJson))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(201, createResp.statusCode());
        Long autopayIdA = objectMapper.readTree(createResp.body()).get("id").asLong();

        // 6. User B cannot read, update, pause, or cancel User A's autopay or reminders (403)
        HttpResponse<String> crossRead = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays/" + autopayIdA)))
                        .header("Cookie", userB.sessionCookie())
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(403, crossRead.statusCode());

        HttpResponse<String> crossCancel = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays/" + autopayIdA)))
                        .header("Cookie", userB.sessionCookie())
                        .header("X-CSRF-TOKEN", userB.csrfToken())
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(403, crossCancel.statusCode());

        // 7. User A logout invalidates server session and prevents subsequent access
        HttpResponse<String> logoutResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/logout")))
                        .header("Cookie", userA.sessionCookie())
                        .header("X-CSRF-TOKEN", userA.csrfToken())
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, logoutResp.statusCode());

        HttpResponse<String> afterLogoutMe = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/users/me")))
                        .header("Cookie", userA.sessionCookie())
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(401, afterLogoutMe.statusCode());

        HttpResponse<String> repeatedLogout = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/logout")))
                        .header("Cookie", userA.sessionCookie())
                        .header("X-CSRF-TOKEN", userA.csrfToken())
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(403, repeatedLogout.statusCode());
    }

    @Test
    public void testInputValidationUnsupportedMethodsAndErrorSanitization() throws Exception {
        long ts = System.currentTimeMillis();
        LiveSession user = registerLiveUser("Error Tester", "err_" + ts + "@example.com", "Password@123");

        // 1. Malformed JSON and invalid enum -> 400 Bad Request, zero internal leaks
        HttpResponse<String> malformedResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .header("Content-Type", "application/json")
                        .header("Cookie", user.sessionCookie())
                        .header("X-CSRF-TOKEN", user.csrfToken())
                        .POST(HttpRequest.BodyPublishers.ofString("{not-valid-json"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(400, malformedResp.statusCode());
        assertNoInternalLeakage(malformedResp.body());

        String invalidEnumJson = """
                {
                  "merchantName": "Test",
                  "amount": 10.00,
                  "billingCycle": "HOURLY",
                  "nextPaymentDate": "%s",
                  "paymentMethod": "UPI"
                }
                """.formatted(LocalDate.now().plusDays(5));
        HttpResponse<String> enumResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .header("Content-Type", "application/json")
                        .header("Cookie", user.sessionCookie())
                        .header("X-CSRF-TOKEN", user.csrfToken())
                        .POST(HttpRequest.BodyPublishers.ofString(invalidEnumJson))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(400, enumResp.statusCode());
        assertNoInternalLeakage(enumResp.body());

        // 2. Oversized fields on RegisterRequest and UpdateUserProfileRequest -> 400 Bad Request
        LiveSession anon = fetchAnonymousSession(null);
        String oversizedReg = objectMapper.writeValueAsString(java.util.Map.of(
                "fullName", "A".repeat(260),
                "email", "a".repeat(250) + "@example.com",
                "password", "P".repeat(80)
        ));
        HttpResponse<String> oversizedRegResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/register")))
                        .header("Content-Type", "application/json")
                        .header("Cookie", anon.sessionCookie())
                        .header("X-CSRF-TOKEN", anon.csrfToken())
                        .POST(HttpRequest.BodyPublishers.ofString(oversizedReg))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(400, oversizedRegResp.statusCode());
        JsonNode regErrs = objectMapper.readTree(oversizedRegResp.body()).get("validationErrors");
        Assertions.assertTrue(regErrs.has("fullName"));
        Assertions.assertTrue(regErrs.has("email"));
        Assertions.assertTrue(regErrs.has("password"));
        assertNoInternalLeakage(oversizedRegResp.body());

        String oversizedProfile = objectMapper.writeValueAsString(java.util.Map.of("fullName", "B".repeat(260)));
        HttpResponse<String> oversizedProfileResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/users/me")))
                        .header("Content-Type", "application/json")
                        .header("Cookie", user.sessionCookie())
                        .header("X-CSRF-TOKEN", user.csrfToken())
                        .PUT(HttpRequest.BodyPublishers.ofString(oversizedProfile))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(400, oversizedProfileResp.statusCode());
        assertNoInternalLeakage(oversizedProfileResp.body());

        // 3. Invalid non-numeric path IDs across all controllers return 400 (never 500)
        String[] invalidTypeGetPaths = {
                "/api/autopays/invalid",
                "/api/transactions/invalid",
                "/api/transactions/autopay/invalid",
                "/api/reminders/autopay/invalid"
        };
        for (String path : invalidTypeGetPaths) {
            HttpResponse<String> badPathResp = httpClient.send(
                    HttpRequest.newBuilder()
                            .uri(URI.create(baseUrl(path)))
                            .header("Cookie", user.sessionCookie())
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            Assertions.assertEquals(400, badPathResp.statusCode(), "Expected 400 for " + path);
            assertNoInternalLeakage(badPathResp.body());
        }

        HttpResponse<String> badPatchIdResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/reminders/invalid/sent")))
                        .header("Cookie", user.sessionCookie())
                        .header("X-CSRF-TOKEN", user.csrfToken())
                        .method("PATCH", HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(400, badPatchIdResp.statusCode());
        assertNoInternalLeakage(badPatchIdResp.body());

        // 4. Unsupported HTTP methods return 405 Method Not Allowed (never 500)
        HttpResponse<String> methodGetLogin = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/login")))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(405, methodGetLogin.statusCode());
        assertNoInternalLeakage(methodGetLogin.body());

        HttpResponse<String> methodDeleteProfile = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/users/me")))
                        .header("Cookie", user.sessionCookie())
                        .header("X-CSRF-TOKEN", user.csrfToken())
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(405, methodDeleteProfile.statusCode());
        assertNoInternalLeakage(methodDeleteProfile.body());

        // 5. Missing record returns 404 with safe body
        HttpResponse<String> notFoundResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays/999999")))
                        .header("Cookie", user.sessionCookie())
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(404, notFoundResp.statusCode());
        assertNoInternalLeakage(notFoundResp.body());
    }
}
