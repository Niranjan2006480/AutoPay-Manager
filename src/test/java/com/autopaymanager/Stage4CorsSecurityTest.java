package com.autopaymanager;

import com.autopaymanager.config.CorsConfig;
import com.autopaymanager.dto.request.CreateAutopayRequest;
import com.autopaymanager.dto.request.RegisterRequest;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.service.RestCsrfService;
import com.autopaymanager.service.UserSessionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test suite for Stage 4 Task 4C: CORS Hardening.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Stage4CorsSecurityTest {

    private static final String TRUSTED_ORIGIN = "http://localhost:5173";
    private static final String UNTRUSTED_ORIGIN = "https://untrusted.example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Autowired
    private UserSessionService userSessionService;

    @Test
    public void testAllowedOriginPreflightMethodsHeadersAndCredentials() throws Exception {
        // 1, 4, 5, 6, 7. Trusted origin preflight works without CSRF token and exposes exact allowed methods/headers
        MvcResult preflightResult = mockMvc.perform(options("/api/autopays")
                        .header(HttpHeaders.ORIGIN, TRUSTED_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type, Accept, X-CSRF-TOKEN"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, TRUSTED_ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andReturn();

        String allowMethods = preflightResult.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS);
        Assertions.assertNotNull(allowMethods);
        for (String method : List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")) {
            Assertions.assertTrue(allowMethods.contains(method), "Missing allowed HTTP method: " + method);
        }

        String allowHeaders = preflightResult.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS);
        Assertions.assertNotNull(allowHeaders);
        Assertions.assertTrue(allowHeaders.contains("Content-Type"));
        Assertions.assertTrue(allowHeaders.contains("Accept"));
        Assertions.assertTrue(allowHeaders.contains("X-CSRF-TOKEN"));
        Assertions.assertFalse(allowHeaders.contains("*"), "Wildcard headers must not be returned");
        Assertions.assertFalse(allowHeaders.contains("Authorization"),
                "Authorization header is not used by session auth and should not be unnecessarily allowed");

        // Verify preflight also works on PATCH and DELETE methods without CSRF token
        mockMvc.perform(options("/api/autopays/1/pause")
                        .header(HttpHeaders.ORIGIN, TRUSTED_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "X-CSRF-TOKEN"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, TRUSTED_ORIGIN));
    }

    @Test
    public void testUntrustedOriginRejectedAndWildcardValidation() throws Exception {
        // 2. Unconfigured origin is rejected on preflight and actual requests
        mockMvc.perform(options("/api/autopays")
                        .header(HttpHeaders.ORIGIN, UNTRUSTED_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));

        mockMvc.perform(get("/api/auth/csrf")
                        .header(HttpHeaders.ORIGIN, UNTRUSTED_ORIGIN))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));

        // 3. Wildcard and empty origins are rejected when credentials are enabled; valid multi-origin list trims whitespace
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> CorsConfig.parseAndValidateAllowedOrigins("*"));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> CorsConfig.parseAndValidateAllowedOrigins("http://localhost:5173, *"));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> CorsConfig.parseAndValidateAllowedOrigins("https://*.example.com"));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> CorsConfig.parseAndValidateAllowedOrigins("   "));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> CorsConfig.parseAndValidateAllowedOrigins("http://localhost:5173, "));

        String[] parsed = CorsConfig.parseAndValidateAllowedOrigins(" http://localhost:5173 , http://127.0.0.1:5173 ");
        Assertions.assertArrayEquals(new String[]{"http://localhost:5173", "http://127.0.0.1:5173"}, parsed);
    }

    @Test
    public void testCrossOriginRequestsPreserveCsrfSessionAuthAndVaadinIsolation() throws Exception {
        // 8. Allowed cross-origin request without CSRF token must still fail CSRF validation (403)
        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, TRUSTED_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"password\":\"test\"}"))
                .andExpect(status().isForbidden())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, TRUSTED_ORIGIN))
                .andExpect(jsonPath("$.message").value("Missing or invalid CSRF token"));

        // 9. Full cross-origin session + CSRF flow works for trusted origin
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf")
                        .header(HttpHeaders.ORIGIN, TRUSTED_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, TRUSTED_ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andReturn();

        MockHttpSession anonSession = (MockHttpSession) csrfResult.getRequest().getSession(false);
        String anonCsrf = objectMapper.readTree(csrfResult.getResponse().getContentAsString())
                .get("csrfToken").asText();

        String email = "cors_user_" + System.currentTimeMillis() + "@example.com";
        RegisterRequest regReq = new RegisterRequest("CORS Tester", email, "Password@123");

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .header(HttpHeaders.ORIGIN, TRUSTED_ORIGIN)
                        .session(anonSession)
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonCsrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regReq)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, TRUSTED_ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) regResult.getRequest().getSession(false);
        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String rotatedCsrf = regJson.get("csrfToken").asText();

        // Authenticated cross-origin POST with session + rotated CSRF token succeeds
        CreateAutopayRequest autopayReq = new CreateAutopayRequest();
        autopayReq.setMerchantName("CORS Fiber");
        autopayReq.setAmount(new BigDecimal("29.99"));
        autopayReq.setBillingCycle(BillingCycle.MONTHLY);
        autopayReq.setNextPaymentDate(LocalDate.now().plusDays(5));
        autopayReq.setPaymentMethod("Credit Card");

        mockMvc.perform(post("/api/autopays")
                        .header(HttpHeaders.ORIGIN, TRUSTED_ORIGIN)
                        .session(authSession)
                        .header(RestCsrfService.CSRF_HEADER_NAME, rotatedCsrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(autopayReq)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, TRUSTED_ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));

        mockMvc.perform(get("/api/autopays")
                        .header(HttpHeaders.ORIGIN, TRUSTED_ORIGIN)
                        .session(authSession))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, TRUSTED_ORIGIN))
                .andExpect(jsonPath("$.length()").value(1));

        // 10. Vaadin routes remain unaffected (CORS mapping is scoped exclusively to /api/**)
        CorsConfigurationSource corsSource = handlerMapping.getCorsConfigurationSource();
        Assertions.assertInstanceOf(UrlBasedCorsConfigurationSource.class, corsSource);
        Map<String, CorsConfiguration> corsConfigs = ((UrlBasedCorsConfigurationSource) corsSource).getCorsConfigurations();
        Assertions.assertTrue(corsConfigs.containsKey("/api/**"), "CORS mapping must cover /api/**");
        Assertions.assertFalse(corsConfigs.containsKey("/**"), "CORS mapping must not broadly cover /** / Vaadin routes");

        CorsConfiguration apiCors = corsConfigs.get("/api/**");
        Assertions.assertEquals(List.of(TRUSTED_ORIGIN), apiCors.getAllowedOrigins());
        Assertions.assertEquals(Boolean.TRUE, apiCors.getAllowCredentials());
        Assertions.assertEquals(List.of("Content-Type", "Accept", "X-CSRF-TOKEN"), apiCors.getAllowedHeaders());

        // Vaadin session service remains intact
        com.vaadin.flow.server.VaadinSession mockVaadin =
                org.mockito.Mockito.mock(com.vaadin.flow.server.VaadinSession.class);
        com.vaadin.flow.server.VaadinSession.setCurrent(mockVaadin);
        try {
            org.mockito.Mockito.when(mockVaadin.getAttribute("LOGGED_IN_USER_ID")).thenReturn(77L);
            Assertions.assertTrue(userSessionService.isLoggedIn());
            Assertions.assertEquals(77L, userSessionService.getLoggedInUserId());
        } finally {
            com.vaadin.flow.server.VaadinSession.setCurrent(null);
        }
    }
}
