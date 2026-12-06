package com.autopaymanager;

import com.autopaymanager.config.CorsConfig;
import com.autopaymanager.config.ProductionSecurityConfig;
import com.autopaymanager.exception.AuthenticationRequiredException;
import com.autopaymanager.service.RestAuthSessionService;
import com.autopaymanager.service.RestCsrfService;
import com.autopaymanager.service.UserSessionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaadin.flow.internal.CurrentInstance;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinServletRequest;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedHttpSession;
import com.vaadin.flow.server.WrappedSession;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateProperties;
import org.springframework.boot.autoconfigure.orm.jpa.JpaProperties;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

/**
 * Stage 5B security test suite verifying real embedded Tomcat Vaadin session rotation
 * on login and registration, complete HttpSession invalidation on logout, REST/Vaadin
 * session isolation, and SameSite/tracking-mode production invariants against autopay_manager_test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(Stage5VaadinSessionSecurityTest.SessionTrackingTestConfig.class)
public class Stage5VaadinSessionSecurityTest {

    private static final String TEST_PROD_DB_URL =
            "jdbc:mysql://prod-db.example.test:3306/autopay_manager?sslMode=VERIFY_IDENTITY&serverTimezone=UTC";
    private static final String TEST_PROD_CORS = "https://app.example.test";

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SessionLifecycleRecorder sessionRecorder;

    @Autowired
    private RestAuthSessionService restAuthSessionService;

    @Autowired
    private UserSessionService userSessionService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @TestConfiguration
    static class SessionTrackingTestConfig {
        @Bean
        SessionLifecycleRecorder sessionLifecycleRecorder() {
            return new SessionLifecycleRecorder();
        }

        @Bean
        ServletListenerRegistrationBean<HttpSessionListener> sessionRecorderListener(SessionLifecycleRecorder recorder) {
            return new ServletListenerRegistrationBean<>(recorder);
        }
    }

    static class SessionLifecycleRecorder implements HttpSessionListener {
        final Map<String, Integer> createdIntervals = new ConcurrentHashMap<>();
        final Set<String> destroyedSessionIds = ConcurrentHashMap.newKeySet();

        @Override
        public void sessionCreated(HttpSessionEvent se) {
            createdIntervals.put(se.getSession().getId(), se.getSession().getMaxInactiveInterval());
        }

        @Override
        public void sessionDestroyed(HttpSessionEvent se) {
            destroyedSessionIds.add(se.getSession().getId());
        }
    }

    @EnableConfigurationProperties({
            ServerProperties.class,
            DataSourceProperties.class,
            HibernateProperties.class,
            JpaProperties.class
    })
    @Import({CorsConfig.class, ProductionSecurityConfig.class})
    private static class ProdValidationSlice {
    }

    private record VaadinInitState(
            String sessionCookie,
            String sessionId,
            int uiId,
            String securityKey,
            int syncId,
            int clientId,
            JsonNode rootJson
    ) {
    }

    private String baseUrl(String path) {
        return "http://localhost:" + port + path;
    }

    private static Optional<String> extractJSessionIdCookie(HttpResponse<?> response) {
        for (String header : response.headers().allValues("Set-Cookie")) {
            if (header.startsWith("JSESSIONID=")) {
                return Optional.of(header.split(";", 2)[0]);
            }
        }
        return Optional.empty();
    }

    private static String sessionIdFromCookie(String cookiePair) {
        return cookiePair.substring("JSESSIONID=".length());
    }

    private static String stripForJsonPrefix(String raw) {
        String prefix = "for(;;);";
        return raw.startsWith(prefix) ? raw.substring(prefix.length()) : raw;
    }

    private JsonNode parseUidlObject(String rawBody) throws Exception {
        JsonNode node = objectMapper.readTree(stripForJsonPrefix(rawBody));
        if (node.isArray() && node.size() > 0) {
            return node.get(0);
        }
        return node;
    }

    private VaadinInitState initVaadinView(String location, String existingCookie) throws Exception {
        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/?v-r=init&location=" + location)))
                .POST(HttpRequest.BodyPublishers.noBody());
        if (existingCookie != null && !existingCookie.isBlank()) {
            reqBuilder.header("Cookie", existingCookie);
        }
        HttpResponse<String> resp = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, resp.statusCode(), "Expected 200 on Vaadin init for location=" + location);

        String cookie = extractJSessionIdCookie(resp).orElse(existingCookie);
        Assertions.assertNotNull(cookie, "Expected JSESSIONID cookie for Vaadin session");

        JsonNode root = parseUidlObject(resp.body());
        JsonNode appConfig = root.path("appConfig");
        JsonNode uidlNode = appConfig.path("uidl");
        JsonNode uidl = uidlNode.isTextual() ? objectMapper.readTree(uidlNode.asText()) : uidlNode;
        int uiId = appConfig.has("v-uiId") ? appConfig.path("v-uiId").asInt(0) : uidl.path("v-uiId").asInt(0);
        String secKey = uidl.path("Vaadin-Security-Key").asText();
        int syncId = uidl.path("syncId").asInt(0);
        int clientId = uidl.path("clientId").asInt(0);

        Assertions.assertFalse(secKey.isBlank(),
                "Expected Vaadin-Security-Key in init UIDL, body=" + resp.body().substring(0, Math.min(400, resp.body().length())));
        VaadinInitState bootstrapState = new VaadinInitState(
                cookie, sessionIdFromCookie(cookie), uiId, secKey, syncId, clientId, uidl);

        // Vaadin 24 attaches route targets upon initial client ui-navigate RPC on root UI node (node=1)
        Map<String, Object> navData = new java.util.HashMap<>();
        navData.put("route", location);
        navData.put("query", "");
        navData.put("appShellTitle", "");
        navData.put("trigger", "client");
        navData.put("historyState", null);
        HttpResponse<String> navResp = sendVaadinRpc(bootstrapState, List.of(
                Map.of("type", "event", "node", 1, "event", "ui-navigate", "data", navData)
        ));
        Assertions.assertEquals(200, navResp.statusCode(), "Expected 200 on ui-navigate for location=" + location);
        String navCookie = extractJSessionIdCookie(navResp).orElse(cookie);
        JsonNode navUidl = parseUidlObject(navResp.body());
        int navSyncId = navUidl.path("syncId").asInt(syncId + 1);
        int navClientId = navUidl.path("clientId").asInt(clientId + 1);
        return new VaadinInitState(
                navCookie, sessionIdFromCookie(navCookie), uiId, secKey, navSyncId, navClientId, navUidl);
    }

    private static String decodeConstant(JsonNode constants, JsonNode valNode) {
        if (valNode == null || valNode.isMissingNode() || valNode.isNull()) {
            return null;
        }
        String raw = valNode.asText();
        if (constants != null && constants.isObject() && constants.has(raw)) {
            return constants.get(raw).asText();
        }
        return raw;
    }

    private static Integer findNodeIdByPutLabelOrText(JsonNode root, String targetTag, String labelOrText) {
        JsonNode changes = root.path("changes");
        JsonNode constants = root.path("constants");
        if (!changes.isArray()) {
            return null;
        }
        java.util.Set<Integer> tagNodes = new java.util.HashSet<>();
        java.util.Map<Integer, String> textByNode = new java.util.HashMap<>();
        java.util.Map<Integer, List<Integer>> childrenByNode = new java.util.HashMap<>();
        for (JsonNode change : changes) {
            String type = change.path("type").asText();
            int node = change.path("node").asInt(-1);
            if ("put".equals(type)) {
                String key = decodeConstant(constants, change.path("key"));
                String val = decodeConstant(constants, change.path("value"));
                if ("tag".equals(key) && targetTag.equals(val)) {
                    tagNodes.add(node);
                } else if ("label".equals(key) || "text".equals(key)) {
                    textByNode.put(node, val);
                }
            } else if ("splice".equals(type)) {
                JsonNode addNodes = change.path("addNodes");
                if (addNodes.isArray()) {
                    List<Integer> kids = childrenByNode.computeIfAbsent(node, k -> new java.util.ArrayList<>());
                    for (JsonNode childNode : addNodes) {
                        kids.add(childNode.asInt(-1));
                    }
                }
            }
        }
        for (int candidate : tagNodes) {
            String val = textByNode.get(candidate);
            if (labelOrText.equals(val)) {
                return candidate;
            }
            List<Integer> kids = childrenByNode.get(candidate);
            if (kids != null) {
                for (int childId : kids) {
                    String childText = textByNode.get(childId);
                    if (childText != null && childText.contains(labelOrText)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private HttpResponse<String> sendVaadinRpc(VaadinInitState state, List<Map<String, Object>> rpcList)
            throws Exception {
        Map<String, Object> payload = Map.of(
                "csrfToken", state.securityKey(),
                "rpc", rpcList,
                "syncId", state.syncId(),
                "clientId", state.clientId()
        );
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/?v-r=uidl&v-uiId=" + state.uiId())))
                .header("Cookie", state.sessionCookie())
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        return httpClient.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private record RestSession(String cookie, String csrfToken) {
    }

    private RestSession createRestAnonSession() throws Exception {
        HttpResponse<String> resp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl("/api/auth/csrf"))).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, resp.statusCode());
        String cookie = extractJSessionIdCookie(resp).orElseThrow();
        String csrf = objectMapper.readTree(resp.body()).get("csrfToken").asText();
        return new RestSession(cookie, csrf);
    }

    private RestSession registerUserViaRest(String name, String email, String password) throws Exception {
        RestSession anon = createRestAnonSession();
        HttpResponse<String> regResp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/register")))
                        .header("Cookie", anon.cookie())
                        .header("X-CSRF-TOKEN", anon.csrfToken())
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(
                                Map.of("fullName", name, "email", email, "password", password))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(201, regResp.statusCode());
        String newCookie = extractJSessionIdCookie(regResp).orElseThrow();
        String newCsrf = objectMapper.readTree(regResp.body()).get("csrfToken").asText();
        return new RestSession(newCookie, newCsrf);
    }

    @Test
    public void testVaadinLoginRotationStaleRestIsolationLogoutAndNavigationInTomcat() throws Exception {
        long ts = System.currentTimeMillis();
        String userAEmail = "vaadin_a_" + ts + "@example.com";
        String userBEmail = "vaadin_b_" + ts + "@example.com";
        String password = "Password@123";

        // Pre-register User A and User B via REST API so credentials exist in autopay_manager_test
        RestSession restUserA = registerUserViaRest("Vaadin User A", userAEmail, password);
        registerUserViaRest("Vaadin User B", userBEmail, password);

        // Verify User A's REST session currently works on /api/users/me
        HttpResponse<String> meBefore = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/users/me")))
                        .header("Cookie", restUserA.cookie())
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, meBefore.statusCode());
        Assertions.assertTrue(meBefore.body().contains(userAEmail));

        // 4 & 5: Reuse User A's active REST/CSRF cookie to open Vaadin /login, then sign in via Vaadin as User B
        String preLoginCookie = restUserA.cookie();
        String preLoginSessionId = sessionIdFromCookie(preLoginCookie);
        String preLoginCsrf = restUserA.csrfToken();

        VaadinInitState loginInit = initVaadinView("login", preLoginCookie);
        Integer emailNode = findNodeIdByPutLabelOrText(loginInit.rootJson(), "vaadin-text-field", "Email Address");
        Integer passNode = findNodeIdByPutLabelOrText(loginInit.rootJson(), "vaadin-password-field", "Password");
        Integer btnNode = findNodeIdByPutLabelOrText(loginInit.rootJson(), "vaadin-button", "Sign In");
        Assertions.assertNotNull(emailNode, "LoginView must render Email Address node; uidl=" + loginInit.rootJson());
        Assertions.assertNotNull(passNode, "LoginView must render Password node");
        Assertions.assertNotNull(btnNode, "LoginView must render Sign In button node");

        HttpResponse<String> loginUidlResp = sendVaadinRpc(loginInit, List.of(
                Map.of("type", "mSync", "node", emailNode, "feature", 1, "property", "value", "value", userBEmail),
                Map.of("type", "mSync", "node", passNode, "feature", 1, "property", "value", "value", password),
                Map.of("type", "event", "node", btnNode, "event", "click", "data", Map.of())
        ));
        Assertions.assertEquals(200, loginUidlResp.statusCode());

        // 1 & 3: Servlet session ID must rotate via Set-Cookie and old HttpSession must be destroyed
        String rotatedLoginCookie = extractJSessionIdCookie(loginUidlResp)
                .orElseThrow(() -> new AssertionError("Vaadin login must issue rotated Set-Cookie JSESSIONID"));
        String rotatedSessionId = sessionIdFromCookie(rotatedLoginCookie);
        Assertions.assertNotEquals(preLoginSessionId, rotatedSessionId, "JSESSIONID must rotate on Vaadin login");
        Assertions.assertTrue(sessionRecorder.destroyedSessionIds.contains(preLoginSessionId),
                "Old pre-login HttpSession must be invalidated on Tomcat during Vaadin login");

        // 10: Active Vaadin UI navigation to DashboardView must remain functional inside the same UIDL response
        String loginUidlJsonText = stripForJsonPrefix(loginUidlResp.body());
        Assertions.assertTrue(loginUidlJsonText.contains("Financial Overview"),
                "Vaadin login must preserve UI session and navigate cleanly to DashboardView");
        Assertions.assertFalse(loginUidlJsonText.contains("\"sessionExpired\":true"),
                "Vaadin login session rotation must not trigger sessionExpired");

        // 6: New rotated HttpSession must enforce 1800-second inactive timeout
        Assertions.assertEquals(1800, sessionRecorder.createdIntervals.get(rotatedSessionId),
                "Rotated Vaadin servlet session must configure 1800s maxInactiveInterval");

        // 3 & 4: Old pre-login JSESSIONID rejected, and User A's stale REST auth NOT retained on User B's rotated cookie
        HttpResponse<String> oldCookieMe = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/users/me")))
                        .header("Cookie", preLoginCookie)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(401, oldCookieMe.statusCode(),
                "Invalidated pre-login JSESSIONID must fail /api/users/me with 401");

        HttpResponse<String> rotatedCookieMe = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/users/me")))
                        .header("Cookie", rotatedLoginCookie)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(401, rotatedCookieMe.statusCode(),
                "Stale REST LOGGED_IN_USER_ID must not be carried across Vaadin session rotation");

        // 5: Pre-login CSRF token must not be reused on the rotated session
        HttpResponse<String> staleCsrfPost = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .header("Cookie", rotatedLoginCookie)
                        .header("X-CSRF-TOKEN", preLoginCsrf)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(403, staleCsrfPost.statusCode(),
                "Pre-login CSRF token must be rejected on rotated session");

        // 7 & 8: Click Logout in MainLayout, then verify underlying HttpSession is invalidated and REST fails
        JsonNode loginRespJson = parseUidlObject(loginUidlResp.body());
        Integer logoutBtnNode = findNodeIdByPutLabelOrText(loginRespJson, "vaadin-button", "Logout");
        Assertions.assertNotNull(logoutBtnNode, "MainLayout must render Logout button node after Dashboard navigation");

        int nextSyncId = loginRespJson.path("syncId").asInt();
        int nextClientId = loginRespJson.path("clientId").asInt();
        VaadinInitState authedDashState = new VaadinInitState(
                rotatedLoginCookie, rotatedSessionId, loginInit.uiId(), loginInit.securityKey(),
                nextSyncId, nextClientId, loginRespJson);

        // Bind a REST CSRF token + REST login on this session BEFORE Vaadin logout so we also prove Vaadin logout clears REST auth
        HttpResponse<String> csrfOnVaadinSession = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/auth/csrf")))
                        .header("Cookie", rotatedLoginCookie)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(200, csrfOnVaadinSession.statusCode());
        String restCsrfAfterVaadinLogin = objectMapper.readTree(csrfOnVaadinSession.body()).get("csrfToken").asText();

        HttpResponse<String> logoutUidlResp = sendVaadinRpc(authedDashState, List.of(
                Map.of("type", "event", "node", logoutBtnNode, "event", "click", "data", Map.of())
        ));
        Assertions.assertEquals(200, logoutUidlResp.statusCode());
        Assertions.assertTrue(sessionRecorder.destroyedSessionIds.contains(rotatedSessionId),
                "Vaadin Logout must invalidate the underlying Tomcat HttpSession");

        // Old rotated session cookie can no longer access Vaadin UIDL or REST protected/CSRF endpoints
        HttpResponse<String> afterLogoutRestMe = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/users/me")))
                        .header("Cookie", rotatedLoginCookie)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(401, afterLogoutRestMe.statusCode(),
                "REST /api/users/me must return 401 after Vaadin logout");

        HttpResponse<String> afterLogoutCsrfCall = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .header("Cookie", rotatedLoginCookie)
                        .header("X-CSRF-TOKEN", restCsrfAfterVaadinLogin)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(403, afterLogoutCsrfCall.statusCode(),
                "State-changing REST request with revoked CSRF after Vaadin logout must return 403");

        HttpResponse<String> uidlAfterLogout = sendVaadinRpc(
                new VaadinInitState(rotatedLoginCookie, rotatedSessionId, loginInit.uiId(),
                        loginInit.securityKey(), nextSyncId + 1, nextClientId + 1, loginRespJson),
                List.of(Map.of("type", "event", "node", logoutBtnNode, "event", "click", "data", Map.of())));
        Assertions.assertTrue(uidlAfterLogout.body().contains("\"sessionExpired\":true"),
                "Subsequent Vaadin UIDL calls on the logged-out JSESSIONID must fail with sessionExpired, got: "
                        + uidlAfterLogout.body());

        // Attempting to navigate to protected /dashboard on a fresh UI with the logged-out cookie forwards to LoginView
        VaadinInitState postLogoutDash = initVaadinView("dashboard", rotatedLoginCookie);
        Assertions.assertNotEquals(rotatedSessionId, postLogoutDash.sessionId(),
                "Logged-out cookie must not resume prior Tomcat HttpSession");
        Assertions.assertTrue(postLogoutDash.rootJson().toString().contains("Sign In to Autopay Manager"),
                "Protected /dashboard after Vaadin logout must forward to LoginView");
    }

    @Test
    public void testVaadinRegistrationRotatesSessionIdInTomcat() throws Exception {
        long ts = System.currentTimeMillis();
        String regEmail = "vaadin_reg_" + ts + "@example.com";
        String password = "Password@123";

        // Start anonymous session with CSRF token first, then open Vaadin /register
        RestSession preAnon = createRestAnonSession();
        String preRegSessionId = sessionIdFromCookie(preAnon.cookie());

        VaadinInitState regInit = initVaadinView("register", preAnon.cookie());
        Integer nameNode = findNodeIdByPutLabelOrText(regInit.rootJson(), "vaadin-text-field", "Full Name");
        Integer emailNode = findNodeIdByPutLabelOrText(regInit.rootJson(), "vaadin-text-field", "Email Address");
        Integer passNode = findNodeIdByPutLabelOrText(regInit.rootJson(), "vaadin-password-field", "Password");
        Integer confirmNode = findNodeIdByPutLabelOrText(regInit.rootJson(), "vaadin-password-field", "Confirm Password");
        Integer submitNode = findNodeIdByPutLabelOrText(regInit.rootJson(), "vaadin-button", "Register Account");

        Assertions.assertNotNull(nameNode);
        Assertions.assertNotNull(emailNode);
        Assertions.assertNotNull(passNode);
        Assertions.assertNotNull(confirmNode);
        Assertions.assertNotNull(submitNode);

        HttpResponse<String> regUidlResp = sendVaadinRpc(regInit, List.of(
                Map.of("type", "mSync", "node", nameNode, "feature", 1, "property", "value", "value", "Stage5 Reg Tester"),
                Map.of("type", "mSync", "node", emailNode, "feature", 1, "property", "value", "value", regEmail),
                Map.of("type", "mSync", "node", passNode, "feature", 1, "property", "value", "value", password),
                Map.of("type", "mSync", "node", confirmNode, "feature", 1, "property", "value", "value", password),
                Map.of("type", "event", "node", submitNode, "event", "click", "data", Map.of())
        ));
        Assertions.assertEquals(200, regUidlResp.statusCode());

        // 2, 3, 5, 6, 10: Registration rotates JSESSIONID, destroys old session, rejects old CSRF, sets 1800s, navigates
        String rotatedRegCookie = extractJSessionIdCookie(regUidlResp)
                .orElseThrow(() -> new AssertionError("Vaadin registration must issue rotated JSESSIONID cookie"));
        String rotatedRegSessionId = sessionIdFromCookie(rotatedRegCookie);
        Assertions.assertNotEquals(preRegSessionId, rotatedRegSessionId, "JSESSIONID must rotate on Vaadin registration");
        Assertions.assertTrue(sessionRecorder.destroyedSessionIds.contains(preRegSessionId),
                "Old pre-registration HttpSession must be destroyed on Tomcat");
        Assertions.assertEquals(1800, sessionRecorder.createdIntervals.get(rotatedRegSessionId));
        Assertions.assertTrue(stripForJsonPrefix(regUidlResp.body()).contains("Financial Overview"),
                "Vaadin registration must navigate cleanly to DashboardView");

        HttpResponse<String> reusedPreCsrf = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/autopays")))
                        .header("Cookie", rotatedRegCookie)
                        .header("X-CSRF-TOKEN", preAnon.csrfToken())
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        Assertions.assertEquals(403, reusedPreCsrf.statusCode(),
                "Pre-registration CSRF token must not be valid on rotated post-registration session");
    }

    @Test
    public void testRepeatedLogoutSafetyAndOtherUserSessionIsolation() {
        // Null VaadinSession and null VaadinRequest
        VaadinSession.setCurrent(null);
        Assertions.assertDoesNotThrow(() -> userSessionService.logout());
        Assertions.assertThrows(IllegalArgumentException.class, () -> userSessionService.setLoggedInUser(null));

        // Repeated logout and non-interference with a different HttpSession on a separate request
        MockHttpSession otherUserHttpSession = new MockHttpSession();
        otherUserHttpSession.setAttribute(RestAuthSessionService.SESSION_USER_ID_KEY, 999L);

        VaadinSession closedOrUnbound = Mockito.mock(VaadinSession.class);
        Mockito.when(closedOrUnbound.getSession()).thenReturn(null);
        VaadinSession.setCurrent(closedOrUnbound);
        try {
            // Simulate a request currently carrying a different user's HttpSession
            MockHttpServletRequest otherRequest = new MockHttpServletRequest();
            otherRequest.setSession(otherUserHttpSession);
            VaadinServletRequest vaadinReq = Mockito.mock(VaadinServletRequest.class);
            Mockito.when(vaadinReq.getWrappedSession(false)).thenReturn(new WrappedHttpSession(otherUserHttpSession));
            CurrentInstance.set(VaadinRequest.class, vaadinReq);
            try {
                // Mock VaadinSession is not stored inside otherUserHttpSession, so logout must NOT invalidate otherUserHttpSession
                userSessionService.logout();
                userSessionService.logout();
                Assertions.assertFalse(otherUserHttpSession.isInvalid(),
                        "Vaadin logout must never invalidate a different user's HttpSession");
                Assertions.assertEquals(999L, otherUserHttpSession.getAttribute(RestAuthSessionService.SESSION_USER_ID_KEY));
            } finally {
                CurrentInstance.set(VaadinRequest.class, null);
            }
        } finally {
            VaadinSession.setCurrent(null);
        }

        // Mocked active VaadinSession bound to its own HttpSession: first logout invalidates, repeat is safe
        MockHttpSession ownHttpSession = new MockHttpSession();
        ownHttpSession.setAttribute(RestAuthSessionService.SESSION_USER_ID_KEY, 55L);
        ownHttpSession.setAttribute(RestCsrfService.SESSION_CSRF_TOKEN_KEY, "tok-55");
        WrappedSession wrappedOwn = new WrappedHttpSession(ownHttpSession);

        VaadinSession ownVaadin = Mockito.mock(VaadinSession.class);
        Mockito.when(ownVaadin.getSession()).thenReturn(wrappedOwn);
        VaadinSession.setCurrent(ownVaadin);
        try {
            userSessionService.logout();
            Assertions.assertTrue(ownHttpSession.isInvalid(), "Bound HttpSession must be invalidated on logout");

            MockHttpServletRequest postLogoutReq = new MockHttpServletRequest();
            postLogoutReq.setSession(ownHttpSession);
            Assertions.assertThrows(AuthenticationRequiredException.class,
                    () -> restAuthSessionService.getRequiredAuthenticatedUserId(postLogoutReq),
                    "REST auth must be rejected after Vaadin logout invalidates bound HttpSession");

            Assertions.assertDoesNotThrow(() -> userSessionService.logout());
        } finally {
            VaadinSession.setCurrent(null);
        }
    }

    @Test
    public void testProductionConfigRejectsMissingOrInsecureSameSiteAndTrackingModes() {
        WebApplicationContextRunner baseValidProd = new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(PropertyPlaceholderAutoConfiguration.class))
                .withInitializer(ctx -> ctx.getEnvironment().getPropertySources().remove("systemEnvironment"))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(ProdValidationSlice.class)
                .withPropertyValues(
                        "spring.profiles.active=prod",
                        "DB_URL=" + TEST_PROD_DB_URL,
                        "DB_USERNAME=prod_test_user",
                        "DB_PASSWORD=prod_test_pass",
                        "CORS_ALLOWED_ORIGINS=" + TEST_PROD_CORS
                );

        // Default application-prod.properties (lax + cookie) succeeds
        baseValidProd.run(ctx -> Assertions.assertNull(ctx.getStartupFailure()));

        // SameSite=strict + cookie also succeeds
        baseValidProd.withPropertyValues("server.servlet.session.cookie.same-site=strict")
                .run(ctx -> Assertions.assertNull(ctx.getStartupFailure()));

        // Insecure/missing SameSite settings must fail startup safely
        baseValidProd.withPropertyValues("server.servlet.session.cookie.same-site=none")
                .run(ctx -> Assertions.assertNotNull(ctx.getStartupFailure(), "Must reject SameSite=none in prod"));
        baseValidProd.withPropertyValues("server.servlet.session.cookie.same-site=")
                .run(ctx -> Assertions.assertNotNull(ctx.getStartupFailure(), "Must reject blank SameSite in prod"));

        // Missing or URL tracking-modes must fail startup safely
        baseValidProd.withPropertyValues("server.servlet.session.tracking-modes=url")
                .run(ctx -> Assertions.assertNotNull(ctx.getStartupFailure(), "Must reject tracking-modes=url"));
        baseValidProd.withPropertyValues("server.servlet.session.tracking-modes=cookie,url")
                .run(ctx -> Assertions.assertNotNull(ctx.getStartupFailure(), "Must reject cookie,url tracking modes"));
        baseValidProd.withPropertyValues("server.servlet.session.tracking-modes=")
                .run(ctx -> Assertions.assertNotNull(ctx.getStartupFailure(), "Must reject blank tracking-modes"));
    }
}
