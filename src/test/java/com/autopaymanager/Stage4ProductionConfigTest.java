package com.autopaymanager;

import com.autopaymanager.config.CorsConfig;
import com.autopaymanager.config.ProductionSecurityConfig;
import com.autopaymanager.dto.request.LoginRequest;
import com.autopaymanager.dto.request.RegisterRequest;
import com.autopaymanager.service.RestCsrfService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateProperties;
import org.springframework.boot.autoconfigure.orm.jpa.JpaProperties;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.server.Cookie;
import org.springframework.boot.web.servlet.server.Session;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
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
 * Integration and configuration test suite for Stage 4 Task 4E:
 * Production Configuration and Environment Security.
 * Uses test-only placeholder values and isolated autopay_manager_test database.
 */
@SpringBootTest(classes = AutopayManagerApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Stage4ProductionConfigTest {

    private static final String TEST_PROD_DB_URL =
            "jdbc:mysql://prod-db.example.test:3306/autopay_manager?sslMode=VERIFY_IDENTITY&serverTimezone=UTC";
    private static final String TEST_PROD_CORS = "https://app.example.test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Environment activeTestEnv;

    @EnableConfigurationProperties({
            ServerProperties.class,
            DataSourceProperties.class,
            HibernateProperties.class,
            JpaProperties.class
    })
    @Import({CorsConfig.class, ProductionSecurityConfig.class})
    private static class ProfileConfigSlice {
    }

    private WebApplicationContextRunner contextRunner(String... properties) {
        return new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(PropertyPlaceholderAutoConfiguration.class))
                .withInitializer(ctx -> ctx.getEnvironment().getPropertySources().remove("systemEnvironment"))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(ProfileConfigSlice.class)
                .withPropertyValues(properties);
    }

    @Test
    public void testDevelopmentProfileRemainsFunctional() {
        // 1. Default/development profile loads cleanly with test placeholder credentials
        contextRunner(
                "DB_USERNAME=dev_test_user",
                "DB_PASSWORD=dev_test_pass"
        ).run(context -> {
            Assertions.assertNull(context.getStartupFailure(), "Dev profile should load cleanly");
            ServerProperties server = context.getBean(ServerProperties.class);
            DataSourceProperties ds = context.getBean(DataSourceProperties.class);
            HibernateProperties hibernate = context.getBean(HibernateProperties.class);
            JpaProperties jpa = context.getBean(JpaProperties.class);
            Environment env = context.getEnvironment();

            Assertions.assertTrue(ds.getUrl().contains("localhost:3306/autopay_manager"));
            Assertions.assertEquals("validate", hibernate.getDdlAuto());
            Assertions.assertEquals(Boolean.FALSE, jpa.getOpenInView());
            Assertions.assertEquals(Duration.ofMinutes(30), server.getServlet().getSession().getTimeout());
            Assertions.assertEquals(Boolean.TRUE, server.getServlet().getSession().getCookie().getHttpOnly());
            Assertions.assertEquals(Cookie.SameSite.LAX, server.getServlet().getSession().getCookie().getSameSite());
            Assertions.assertNotEquals(Boolean.TRUE, server.getServlet().getSession().getCookie().getSecure());
            Assertions.assertEquals("http://localhost:5173", env.getProperty("app.cors.allowed-origins"));
        });
    }

    @Test
    public void testProductionProfileLoadsWithVerifiedSecuritySettings() {
        // 2, 4, 5, 6, 7, 8, 9, 11, 12. Production profile loads with test-only env values and enforces all invariants
        contextRunner(
                "spring.profiles.active=prod",
                "DB_URL=" + TEST_PROD_DB_URL,
                "DB_USERNAME=prod_test_user",
                "DB_PASSWORD=prod_test_pass",
                "CORS_ALLOWED_ORIGINS=" + TEST_PROD_CORS
        ).run(context -> {
            Assertions.assertNull(context.getStartupFailure(), "Prod profile should start when all valid env vars exist");

            ServerProperties server = context.getBean(ServerProperties.class);
            DataSourceProperties ds = context.getBean(DataSourceProperties.class);
            HibernateProperties hibernate = context.getBean(HibernateProperties.class);
            JpaProperties jpa = context.getBean(JpaProperties.class);
            Environment env = context.getEnvironment();

            // 4, 5, 6, 7, 8. Session and cookie security in production
            Assertions.assertEquals(Boolean.TRUE, server.getServlet().getSession().getCookie().getSecure());
            Assertions.assertEquals(Boolean.TRUE, server.getServlet().getSession().getCookie().getHttpOnly());
            Assertions.assertEquals(Cookie.SameSite.LAX, server.getServlet().getSession().getCookie().getSameSite());
            Assertions.assertEquals(Set.of(Session.SessionTrackingMode.COOKIE),
                    server.getServlet().getSession().getTrackingModes());
            Assertions.assertEquals(Duration.ofMinutes(30), server.getServlet().getSession().getTimeout());

            // Reverse proxy forwarded-header strategy and error sanitization
            Assertions.assertEquals(ServerProperties.ForwardHeadersStrategy.NATIVE,
                    server.getForwardHeadersStrategy());
            Assertions.assertEquals("127.0.0.1", server.getAddress().getHostAddress());

            // 9. Explicit CORS origin without localhost fallback
            Assertions.assertEquals(TEST_PROD_CORS, env.getProperty("app.cors.allowed-origins"));

            // 11, 12. Hibernate validate and verified DB TLS URL
            Assertions.assertEquals("validate", hibernate.getDdlAuto());
            Assertions.assertEquals(Boolean.FALSE, jpa.getOpenInView());
            Assertions.assertFalse(jpa.isShowSql());
            Assertions.assertEquals(TEST_PROD_DB_URL, ds.getUrl());
            Assertions.assertDoesNotThrow(() -> ProductionSecurityConfig.validateDatabaseTls(ds.getUrl()));
        });
    }

    @Test
    public void testProductionProfileFailsSafelyOnMissingOrInsecureSettings() {
        // 3. Missing DB_URL fails startup safely (no fallback to localhost)
        contextRunner(
                "spring.profiles.active=prod",
                "DB_USERNAME=prod_test_user",
                "DB_PASSWORD=prod_test_pass",
                "CORS_ALLOWED_ORIGINS=" + TEST_PROD_CORS
        ).run(context -> Assertions.assertNotNull(context.getStartupFailure(),
                "Prod profile must fail when DB_URL is missing"));

        // 3. Missing DB_PASSWORD fails startup safely
        contextRunner(
                "spring.profiles.active=prod",
                "DB_URL=" + TEST_PROD_DB_URL,
                "DB_USERNAME=prod_test_user",
                "CORS_ALLOWED_ORIGINS=" + TEST_PROD_CORS
        ).run(context -> Assertions.assertNotNull(context.getStartupFailure(),
                "Prod profile must fail when DB_PASSWORD is missing"));

        // 3 & 9. Missing CORS_ALLOWED_ORIGINS fails startup safely (no localhost fallback)
        contextRunner(
                "spring.profiles.active=prod",
                "DB_URL=" + TEST_PROD_DB_URL,
                "DB_USERNAME=prod_test_user",
                "DB_PASSWORD=prod_test_pass"
        ).run(context -> Assertions.assertNotNull(context.getStartupFailure(),
                "Prod profile must fail when CORS_ALLOWED_ORIGINS is missing"));

        // 10. Wildcard CORS origin is rejected in production
        contextRunner(
                "spring.profiles.active=prod",
                "DB_URL=" + TEST_PROD_DB_URL,
                "DB_USERNAME=prod_test_user",
                "DB_PASSWORD=prod_test_pass",
                "CORS_ALLOWED_ORIGINS=*"
        ).run(context -> Assertions.assertNotNull(context.getStartupFailure(),
                "Prod profile must reject wildcard '*' CORS origin"));

        // 12. Disabling database TLS verification fails startup safely
        String[] insecureUrls = {
                "jdbc:mysql://prod-db.example.test:3306/autopay_manager?useSSL=false",
                "jdbc:mysql://prod-db.example.test:3306/autopay_manager?sslMode=DISABLED",
                "jdbc:mysql://prod-db.example.test:3306/autopay_manager?sslMode=REQUIRED",
                "jdbc:mysql://prod-db.example.test:3306/autopay_manager?useSSL=true&verifyServerCertificate=false",
                "jdbc:mysql://prod-db.example.test:3306/autopay_manager?sslMode=VERIFY_IDENTITY&allowPublicKeyRetrieval=true",
                "jdbc:mysql://prod-db.example.test:3306/autopay_manager?serverTimezone=UTC"
        };
        for (String insecureUrl : insecureUrls) {
            contextRunner(
                    "spring.profiles.active=prod",
                    "DB_URL=" + insecureUrl,
                    "DB_USERNAME=prod_test_user",
                    "DB_PASSWORD=prod_test_pass",
                    "CORS_ALLOWED_ORIGINS=" + TEST_PROD_CORS
            ).run(context -> Assertions.assertNotNull(context.getStartupFailure(),
                    "Prod profile must reject insecure DB URL: " + insecureUrl));
        }
    }

    @Test
    public void testIsolatedTestDatabaseAndExistingCsrfSessionBehaviorIntact() throws Exception {
        // 13. Test database configuration remains strictly isolated to autopay_manager_test
        String testDbUrl = activeTestEnv.getProperty("spring.datasource.url", "");
        Assertions.assertTrue(testDbUrl.contains("autopay_manager_test"),
                "Tests must run strictly against autopay_manager_test");
        Assertions.assertEquals("create-drop", activeTestEnv.getProperty("spring.jpa.hibernate.ddl-auto"));

        // 14. Existing CSRF and session authentication behavior remains intact
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andReturn();

        MockHttpSession anonSession = (MockHttpSession) csrfResult.getRequest().getSession(false);
        String anonCsrf = objectMapper.readTree(csrfResult.getResponse().getContentAsString())
                .get("csrfToken").asText();

        String email = "prod_cfg_test_" + System.currentTimeMillis() + "@example.com";
        RegisterRequest regReq = new RegisterRequest("Prod Config Tester", email, "Password@123");

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .session(anonSession)
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonCsrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regReq)))
                .andExpect(status().isCreated())
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) regResult.getRequest().getSession(false);
        String rotatedCsrf = objectMapper.readTree(regResult.getResponse().getContentAsString())
                .get("csrfToken").asText();
        Assertions.assertNotEquals(anonCsrf, rotatedCsrf);
        Assertions.assertEquals(1800, authSession.getMaxInactiveInterval());

        mockMvc.perform(get("/api/users/me").session(authSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email.toLowerCase()));

        mockMvc.perform(post("/api/auth/logout")
                        .session(authSession)
                        .header(RestCsrfService.CSRF_HEADER_NAME, rotatedCsrf))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me").session(authSession))
                .andExpect(status().isUnauthorized());

        // Re-login still works cleanly
        MvcResult loginCsrfResult = mockMvc.perform(get("/api/auth/csrf")).andReturn();
        MockHttpSession loginAnon = (MockHttpSession) loginCsrfResult.getRequest().getSession(false);
        String loginAnonToken = objectMapper.readTree(loginCsrfResult.getResponse().getContentAsString())
                .get("csrfToken").asText();

        mockMvc.perform(post("/api/auth/login")
                        .session(loginAnon)
                        .header(RestCsrfService.CSRF_HEADER_NAME, loginAnonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, "Password@123"))))
                .andExpect(status().isOk());
    }
}
