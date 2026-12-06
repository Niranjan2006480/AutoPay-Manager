package com.autopaymanager;

import com.autopaymanager.dto.request.LoginRequest;
import com.autopaymanager.dto.request.RegisterRequest;
import com.autopaymanager.service.RestAuthSessionService;
import com.autopaymanager.service.RestCsrfService;
import com.autopaymanager.service.UserSessionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.Cookie;
import org.springframework.boot.web.servlet.server.Session;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test suite for Stage 4 Task 4B: Session Security Hardening.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Stage4SessionSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ServerProperties serverProperties;

    @Autowired
    private RestAuthSessionService restAuthSessionService;

    @Autowired
    private UserSessionService userSessionService;

    private record SessionCsrf(MockHttpSession session, String csrfToken) {
    }

    private SessionCsrf fetchAnonymousCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        String token = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("csrfToken").asText();
        return new SessionCsrf(session, token);
    }

    private SessionCsrf registerUser(String fullName, String email, String password) throws Exception {
        SessionCsrf anon = fetchAnonymousCsrf();
        RegisterRequest req = new RegisterRequest(fullName, email, password);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .session(anon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) result.getRequest().getSession(false);
        String rotatedToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("csrfToken").asText();
        return new SessionCsrf(authSession, rotatedToken);
    }

    @Test
    public void testSessionConfigurationProperties() {
        // 1. Session timeout configuration (30 minutes)
        Assertions.assertEquals(Duration.ofMinutes(30),
                serverProperties.getServlet().getSession().getTimeout());

        // 3. Cookie-only session tracking (no URL rewriting)
        Set<Session.SessionTrackingMode> trackingModes = serverProperties.getServlet().getSession().getTrackingModes();
        Assertions.assertEquals(Set.of(Session.SessionTrackingMode.COOKIE), trackingModes);
        MockHttpServletResponse mockResponse = new MockHttpServletResponse();
        Assertions.assertFalse(mockResponse.encodeURL("/api/autopays").contains("jsessionid"));

        // 4. HttpOnly cookie configuration
        Assertions.assertEquals(Boolean.TRUE,
                serverProperties.getServlet().getSession().getCookie().getHttpOnly());

        // 5. SameSite=Lax and Secure NOT forced globally in local/dev configuration
        Assertions.assertEquals(Cookie.SameSite.LAX,
                serverProperties.getServlet().getSession().getCookie().getSameSite());
        Assertions.assertNotEquals(Boolean.TRUE,
                serverProperties.getServlet().getSession().getCookie().getSecure());
    }

    @Test
    public void testSessionFixationTimeoutRotationFailedLoginAndLogout() throws Exception {
        String email = "session_sec_" + System.currentTimeMillis() + "@example.com";
        String password = "Password@123";
        registerUser("Session Tester", email, password);

        // 12. Failed login with valid CSRF does not authenticate or prematurely invalidate anonymous session
        SessionCsrf anonBeforeFail = fetchAnonymousCsrf();
        LoginRequest wrongLogin = new LoginRequest(email, "WrongPassword@999");
        mockMvc.perform(post("/api/auth/login")
                        .session(anonBeforeFail.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonBeforeFail.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongLogin)))
                .andExpect(status().isUnauthorized());

        Assertions.assertFalse(anonBeforeFail.session().isInvalid());
        Assertions.assertNull(anonBeforeFail.session().getAttribute(RestAuthSessionService.SESSION_USER_ID_KEY));
        mockMvc.perform(get("/api/users/me").session(anonBeforeFail.session()))
                .andExpect(status().isUnauthorized());

        // 6, 7, 8. Valid login changes session ID, invalidates anonymous session, rotates CSRF, sets 1800s timeout
        SessionCsrf anonBeforeLogin = fetchAnonymousCsrf();
        String anonSessionId = anonBeforeLogin.session().getId();

        LoginRequest validLogin = new LoginRequest(email, password);
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .session(anonBeforeLogin.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonBeforeLogin.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String rotatedCsrfToken = loginJson.get("csrfToken").asText();

        Assertions.assertNotNull(authSession);
        Assertions.assertTrue(anonBeforeLogin.session().isInvalid(), "Anonymous session must be invalidated on login");
        Assertions.assertNotEquals(anonSessionId, authSession.getId(), "Session ID must change after login");
        Assertions.assertNotEquals(anonBeforeLogin.csrfToken(), rotatedCsrfToken, "CSRF token must rotate on login");

        // 2. 1800-second inactive interval enforced on authenticated session
        Assertions.assertEquals(RestAuthSessionService.SESSION_TIMEOUT_SECONDS, authSession.getMaxInactiveInterval());
        Assertions.assertEquals(1800, authSession.getMaxInactiveInterval());

        // 11. Old invalidated anonymous session cannot access protected endpoints
        mockMvc.perform(get("/api/users/me").session(anonBeforeLogin.session()))
                .andExpect(status().isUnauthorized());

        // 10. Logout invalidates session and revokes CSRF token; repeated logout behaves safely
        mockMvc.perform(post("/api/auth/logout")
                        .session(authSession)
                        .header(RestCsrfService.CSRF_HEADER_NAME, rotatedCsrfToken))
                .andExpect(status().isOk());

        Assertions.assertTrue(authSession.isInvalid());
        mockMvc.perform(get("/api/users/me").session(authSession))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/autopays").session(authSession))
                .andExpect(status().isUnauthorized());

        // Repeated logout at service layer and via anonymous session succeeds safely without exceptions
        MockHttpServletRequest unauthRequest = new MockHttpServletRequest();
        Assertions.assertDoesNotThrow(() -> restAuthSessionService.logout(unauthRequest));

        SessionCsrf anonAfterLogout = fetchAnonymousCsrf();
        mockMvc.perform(post("/api/auth/logout")
                        .session(anonAfterLogout.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonAfterLogout.csrfToken()))
                .andExpect(status().isOk());
    }

    @Test
    public void testExpiredSessionRejectionAndNewSessionCreation() throws Exception {
        String email = "session_exp_" + System.currentTimeMillis() + "@example.com";
        String password = "Password@123";
        SessionCsrf authed = registerUser("Expiry Tester", email, password);

        // 9. Simulate session inactivity expiration past maxInactiveInterval (1s)
        authed.session().setMaxInactiveInterval(1);
        Thread.sleep(1150L);

        mockMvc.perform(get("/api/users/me").session(authed.session()))
                .andExpect(status().isUnauthorized());
        Assertions.assertTrue(authed.session().isInvalid(),
                "Expired session must be invalidated and rejected");

        // State-changing call with expired session must also be rejected (403 CSRF)
        mockMvc.perform(post("/api/autopays")
                        .session(authed.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, authed.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        // New session creation after expiration via fresh CSRF + login works cleanly
        SessionCsrf freshAnon = fetchAnonymousCsrf();
        LoginRequest relogin = new LoginRequest(email, password);
        MvcResult reloginResult = mockMvc.perform(post("/api/auth/login")
                        .session(freshAnon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, freshAnon.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(relogin)))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession newAuthSession = (MockHttpSession) reloginResult.getRequest().getSession(false);
        Assertions.assertNotNull(newAuthSession);
        Assertions.assertNotEquals(authed.session().getId(), newAuthSession.getId());
        Assertions.assertEquals(1800, newAuthSession.getMaxInactiveInterval());

        mockMvc.perform(get("/api/users/me").session(newAuthSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email.toLowerCase()));
    }

    @Test
    public void testVaadinUserSessionServiceRemainsFunctional() {
        // 13. Vaadin UserSessionService remains functional
        com.vaadin.flow.server.VaadinSession mockVaadin =
                org.mockito.Mockito.mock(com.vaadin.flow.server.VaadinSession.class);
        com.vaadin.flow.server.VaadinSession.setCurrent(mockVaadin);
        try {
            userSessionService.setLoggedInUser(42L);
            org.mockito.Mockito.verify(mockVaadin).setAttribute("LOGGED_IN_USER_ID", 42L);

            org.mockito.Mockito.when(mockVaadin.getAttribute("LOGGED_IN_USER_ID")).thenReturn(42L);
            Assertions.assertTrue(userSessionService.isLoggedIn());
            Assertions.assertEquals(42L, userSessionService.getLoggedInUserId());

            userSessionService.logout();
            org.mockito.Mockito.verify(mockVaadin).setAttribute("LOGGED_IN_USER_ID", null);
            org.mockito.Mockito.verify(mockVaadin).close();
        } finally {
            com.vaadin.flow.server.VaadinSession.setCurrent(null);
        }
    }
}
