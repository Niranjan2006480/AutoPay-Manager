package com.autopaymanager;

import com.autopaymanager.config.CsrfProtectionInterceptor;
import com.autopaymanager.dto.request.CreateAutopayRequest;
import com.autopaymanager.dto.request.LoginRequest;
import com.autopaymanager.dto.request.RegisterRequest;
import com.autopaymanager.dto.request.UpdateUserProfileRequest;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.service.RestCsrfService;
import com.autopaymanager.service.UserSessionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Focused integration test suite for Stage 4 Task 4A: Session-Bound CSRF Protection.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Stage4CsrfProtectionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserSessionService userSessionService;

    @Autowired
    private List<HandlerMapping> handlerMappings;

    private record SessionCsrf(MockHttpSession session, String csrfToken) {
    }

    private SessionCsrf fetchAnonymousCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andExpect(jsonPath("$.headerName").value(RestCsrfService.CSRF_HEADER_NAME))
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new SessionCsrf(session, json.get("csrfToken").asText());
    }

    private SessionCsrf registerAuthenticatedUser(String fullName, String email, String password) throws Exception {
        SessionCsrf anon = fetchAnonymousCsrf();
        RegisterRequest registerRequest = new RegisterRequest(fullName, email, password);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .session(anon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) result.getRequest().getSession(false);
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new SessionCsrf(authSession, json.get("csrfToken").asText());
    }

    @Test
    public void testCsrfGenerationStorageValidationAndSafeMethods() throws Exception {
        // 1. Anonymous CSRF token generation & 2. Token stored in session
        SessionCsrf anon = fetchAnonymousCsrf();
        Assertions.assertNotNull(anon.session());
        Object storedToken = anon.session().getAttribute(RestCsrfService.SESSION_CSRF_TOKEN_KEY);
        Assertions.assertEquals(anon.csrfToken(), storedToken);

        String email = "csrf_user_" + System.currentTimeMillis() + "@example.com";
        String password = "Password@123";

        // 11. Registration with anonymous CSRF rotates token
        SessionCsrf authed = registerAuthenticatedUser("CSRF Tester", email, password);
        Assertions.assertNotEquals(anon.csrfToken(), authed.csrfToken(),
                "Registration must rotate the CSRF token on the newly authenticated session");
        Assertions.assertEquals(authed.csrfToken(),
                authed.session().getAttribute(RestCsrfService.SESSION_CSRF_TOKEN_KEY));

        // 6. GET request works without CSRF token
        mockMvc.perform(get("/api/autopays").session(authed.session()))
                .andExpect(status().isOk());

        // 7. OPTIONS preflight works without CSRF token
        mockMvc.perform(options("/api/autopays")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk());

        // 3. Missing token rejected (403)
        CreateAutopayRequest createReq = new CreateAutopayRequest();
        createReq.setMerchantName("Spotify");
        createReq.setAmount(new BigDecimal("11.99"));
        createReq.setBillingCycle(BillingCycle.MONTHLY);
        createReq.setNextPaymentDate(LocalDate.now().plusDays(7));
        createReq.setPaymentMethod("UPI");

        mockMvc.perform(post("/api/autopays")
                        .session(authed.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Missing or invalid CSRF token"));

        // 4. Invalid token rejected (403)
        mockMvc.perform(post("/api/autopays")
                        .session(authed.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, "wrong-invalid-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // 13. Old anonymous token rejected after rotation
        mockMvc.perform(post("/api/autopays")
                        .session(authed.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isForbidden());

        // 5. Valid token accepted (201)
        mockMvc.perform(post("/api/autopays")
                        .session(authed.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, authed.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.merchantName").value("Spotify"));
    }

    @Test
    public void testAuthCsrfEnforcementRotationLogoutAndUnauthenticatedBypassBlocked() throws Exception {
        String email = "csrf_auth_" + System.currentTimeMillis() + "@example.com";
        String password = "Password@123";

        // 9. Registration rejects missing CSRF token
        RegisterRequest registerReq = new RegisterRequest("Auth Tester", email, password);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // 8. Login rejects missing CSRF token
        LoginRequest loginReq = new LoginRequest(email, password);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // Register cleanly first
        registerAuthenticatedUser("Auth Tester", email, password);

        // 10. Successful login uses anonymous session's CSRF token and rotates token on new session
        SessionCsrf preLogin = fetchAnonymousCsrf();
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .session(preLogin.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, preLogin.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andReturn();

        MockHttpSession loggedInSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        String rotatedLoginToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("csrfToken").asText();
        Assertions.assertNotEquals(preLogin.csrfToken(), rotatedLoginToken);
        Assertions.assertTrue(preLogin.session().isInvalid(), "Pre-login session must be invalidated on login");

        // 13. Old pre-login token is rejected against the newly authenticated session
        UpdateUserProfileRequest profileUpdate = new UpdateUserProfileRequest("Updated Name");
        mockMvc.perform(put("/api/users/me")
                        .session(loggedInSession)
                        .header(RestCsrfService.CSRF_HEADER_NAME, preLogin.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileUpdate)))
                .andExpect(status().isForbidden());

        // 12. Logout requires valid CSRF token and invalidates both session and CSRF token
        mockMvc.perform(post("/api/auth/logout")
                        .session(loggedInSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/logout")
                        .session(loggedInSession)
                        .header(RestCsrfService.CSRF_HEADER_NAME, rotatedLoginToken))
                .andExpect(status().isOk());

        Assertions.assertTrue(loggedInSession.isInvalid(), "Logout must invalidate HttpSession");

        // Subsequent authenticated GET fails with 401 and POST fails with 403
        mockMvc.perform(get("/api/users/me").session(loggedInSession))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/users/me")
                        .session(loggedInSession)
                        .header(RestCsrfService.CSRF_HEADER_NAME, rotatedLoginToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileUpdate)))
                .andExpect(status().isForbidden());

        // 14. Unauthenticated state-changing requests cannot bypass CSRF validation
        mockMvc.perform(post("/api/autopays")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Hacker\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/autopays/1/pause"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/autopays/1"))
                .andExpect(status().isForbidden());

        // Even with an anonymous CSRF token, unauthenticated protected calls still fail with 401
        SessionCsrf anonOnly = fetchAnonymousCsrf();
        mockMvc.perform(patch("/api/autopays/1/pause")
                        .session(anonOnly.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonOnly.csrfToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void testVaadinRoutesRemainUnaffectedByApiCsrfInterceptor() throws Exception {
        // 15. Verify CsrfProtectionInterceptor is attached to /api/** routes
        MockHttpServletRequest apiPost = new MockHttpServletRequest("POST", "/api/autopays");
        ServletRequestPathUtils.parseAndCache(apiPost);
        boolean apiHasCsrfInterceptor = false;
        for (HandlerMapping mapping : handlerMappings) {
            HandlerExecutionChain chain = mapping.getHandler(apiPost);
            if (chain != null && chain.getInterceptorList().stream()
                    .anyMatch(CsrfProtectionInterceptor.class::isInstance)) {
                apiHasCsrfInterceptor = true;
            }
        }
        Assertions.assertTrue(apiHasCsrfInterceptor,
                "/api/** routes must include CsrfProtectionInterceptor");

        // Verify Vaadin routes (/login, /register, /dashboard, /?v-r=uidl, /VAADIN/**) do NOT include CsrfProtectionInterceptor
        String[] vaadinPaths = {"/login", "/register", "/dashboard", "/autopays", "/?v-r=uidl", "/VAADIN/push"};
        for (String vaadinPath : vaadinPaths) {
            MockHttpServletRequest vaadinPost = new MockHttpServletRequest("POST", vaadinPath);
            ServletRequestPathUtils.parseAndCache(vaadinPost);
            for (HandlerMapping mapping : handlerMappings) {
                HandlerExecutionChain chain = mapping.getHandler(vaadinPost);
                if (chain != null) {
                    boolean intercepted = chain.getInterceptorList().stream()
                            .anyMatch(CsrfProtectionInterceptor.class::isInstance);
                    Assertions.assertFalse(intercepted,
                            "Vaadin route " + vaadinPath + " must not be intercepted by CsrfProtectionInterceptor");
                }
            }
        }

        // Verify Vaadin's UserSessionService remains intact
        com.vaadin.flow.server.VaadinSession mockVaadin = org.mockito.Mockito.mock(com.vaadin.flow.server.VaadinSession.class);
        com.vaadin.flow.server.VaadinSession.setCurrent(mockVaadin);
        org.mockito.Mockito.when(mockVaadin.getAttribute("LOGGED_IN_USER_ID")).thenReturn(99L);
        Assertions.assertTrue(userSessionService.isLoggedIn());
        Assertions.assertEquals(99L, userSessionService.getLoggedInUserId());
        com.vaadin.flow.server.VaadinSession.setCurrent(null);
    }
}
