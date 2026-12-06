package com.autopaymanager;

import com.autopaymanager.dto.request.CreateAutopayRequest;
import com.autopaymanager.dto.request.LoginRequest;
import com.autopaymanager.dto.request.RegisterRequest;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.PaymentTransaction;
import com.autopaymanager.entity.TransactionStatus;
import com.autopaymanager.entity.User;
import com.autopaymanager.repository.AutopayRepository;
import com.autopaymanager.repository.UserRepository;
import com.autopaymanager.service.PaymentTransactionService;
import com.autopaymanager.service.RestCsrfService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Stage 4 Task 4D Authorization & Security Audit Test Suite.
 * Proves authentication isolation, ownership enforcement, mass-assignment resistance,
 * input bounds validation, CSRF enforcement, and sensitive-data exclusion against autopay_manager_test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Stage4AuthorizationAuditTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentTransactionService paymentTransactionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AutopayRepository autopayRepository;

    private record AuthContext(Long userId, String email, MockHttpSession session, String csrfToken) {
    }

    private AuthContext fetchAnonymousCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        String token = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("csrfToken").asText();
        return new AuthContext(null, null, session, token);
    }

    private AuthContext registerAndAuthenticate(String fullName, String email, String password) throws Exception {
        AuthContext anon = fetchAnonymousCsrf();
        RegisterRequest req = new RegisterRequest(fullName, email, password);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .session(anon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        Assertions.assertFalse(body.contains("passwordHash"), "Registration response must never expose passwordHash");
        JsonNode json = objectMapper.readTree(body);
        Long userId = json.get("user").get("id").asLong();
        String rotatedToken = json.get("csrfToken").asText();
        MockHttpSession authSession = (MockHttpSession) result.getRequest().getSession(false);
        return new AuthContext(userId, email.toLowerCase(), authSession, rotatedToken);
    }

    @Test
    public void testAnonymousRejectionAndCsrfEnforcementAcrossAllModules() throws Exception {
        // Anonymous GET requests on protected endpoints must return 401
        mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/autopays")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/autopays/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/autopays/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/transactions/autopay/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/transactions/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reminders")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reminders/autopay/1")).andExpect(status().isUnauthorized());

        // Anonymous state-changing requests without CSRF must return 403
        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Anon\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/autopays")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/reminders/1/sent"))
                .andExpect(status().isForbidden());

        // Anonymous state-changing requests WITH anonymous CSRF token (no auth) must return 401
        AuthContext anon = fetchAnonymousCsrf();
        mockMvc.perform(put("/api/users/me")
                        .session(anon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Anon\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/autopays/1/pause")
                        .session(anon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/reminders/1/cancel")
                        .session(anon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void testCrossUserOwnershipIsolationAcrossAutopaysTransactionsAndReminders() throws Exception {
        long ts = System.currentTimeMillis();
        AuthContext userA = registerAndAuthenticate("User A", "audit_a_" + ts + "@example.com", "Password@123");
        AuthContext userB = registerAndAuthenticate("User B", "audit_b_" + ts + "@example.com", "Password@123");

        // User A creates an autopay (automatically generates 3 reminders)
        CreateAutopayRequest createReq = new CreateAutopayRequest();
        createReq.setMerchantName("User A Broadband");
        createReq.setAmount(new BigDecimal("55.00"));
        createReq.setBillingCycle(BillingCycle.MONTHLY);
        createReq.setNextPaymentDate(LocalDate.now().plusDays(10));
        createReq.setPaymentMethod("Credit Card");

        MvcResult createResult = mockMvc.perform(post("/api/autopays")
                        .session(userA.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, userA.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn();

        Long autopayIdA = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Seed transaction owned by User A
        PaymentTransaction tx = new PaymentTransaction();
        tx.setAmount(new BigDecimal("55.00"));
        tx.setTransactionDate(LocalDate.now());
        tx.setTransactionStatus(TransactionStatus.SUCCESSFUL);
        tx.setTransactionReference("TXN-AUDIT-" + ts);
        PaymentTransaction savedTxA = paymentTransactionService.addTransaction(autopayIdA, userA.userId(), tx);

        // User A reads own autopay, summary, transaction, reminders
        String autopayBody = mockMvc.perform(get("/api/autopays/{id}", autopayIdA).session(userA.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userA.userId()))
                .andReturn().getResponse().getContentAsString();
        Assertions.assertFalse(autopayBody.contains("passwordHash"));

        String summaryBody = mockMvc.perform(get("/api/autopays/summary").session(userA.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeAutopaysCount").value(1))
                .andReturn().getResponse().getContentAsString();
        Assertions.assertFalse(summaryBody.contains("passwordHash"));

        String txBody = mockMvc.perform(get("/api/transactions/{id}", savedTxA.getId()).session(userA.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionReference").value("TXN-AUDIT-" + ts))
                .andReturn().getResponse().getContentAsString();
        Assertions.assertFalse(txBody.contains("passwordHash"));

        MvcResult remResultA = mockMvc.perform(get("/api/reminders").session(userA.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn();
        String remBody = remResultA.getResponse().getContentAsString();
        Assertions.assertFalse(remBody.contains("passwordHash"));
        Long reminderIdA = objectMapper.readTree(remBody).get(0).get("id").asLong();

        // User B list/summary endpoints show zero records of User A
        mockMvc.perform(get("/api/autopays").session(userB.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/autopays/summary").session(userB.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeAutopaysCount").value(0))
                .andExpect(jsonPath("$.pendingRemindersCount").value(0));
        mockMvc.perform(get("/api/reminders").session(userB.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Cross-user read denial (403 Forbidden)
        mockMvc.perform(get("/api/autopays/{id}", autopayIdA).session(userB.session()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/transactions/autopay/{autopayId}", autopayIdA).session(userB.session()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/transactions/{txId}", savedTxA.getId()).session(userB.session()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reminders/autopay/{autopayId}", autopayIdA).session(userB.session()))
                .andExpect(status().isForbidden());

        // Cross-user update & status-change denial (403 Forbidden)
        String updateJson = """
                {
                  "merchantName": "Hijacked Merchant",
                  "amount": 1.00,
                  "billingCycle": "MONTHLY",
                  "nextPaymentDate": "%s",
                  "paymentMethod": "UPI"
                }
                """.formatted(LocalDate.now().plusDays(15));
        mockMvc.perform(put("/api/autopays/{id}", autopayIdA)
                        .session(userB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, userB.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/autopays/{id}/pause", autopayIdA)
                        .session(userB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, userB.csrfToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/autopays/{id}/resume", autopayIdA)
                        .session(userB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, userB.csrfToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/reminders/{id}/sent", reminderIdA)
                        .session(userB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, userB.csrfToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/reminders/{id}/cancel", reminderIdA)
                        .session(userB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, userB.csrfToken()))
                .andExpect(status().isForbidden());

        // Cross-user delete/cancel denial (403 Forbidden) and User A record remains intact
        mockMvc.perform(delete("/api/autopays/{id}", autopayIdA)
                        .session(userB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, userB.csrfToken()))
                .andExpect(status().isForbidden());

        Autopay untouched = autopayRepository.findById(autopayIdA).orElseThrow();
        Assertions.assertEquals("User A Broadband", untouched.getMerchantName());
        Assertions.assertEquals(AutopayStatus.ACTIVE, untouched.getStatus());
        Assertions.assertEquals(userA.userId(), untouched.getUser().getId());
    }

    @Test
    public void testUserIdTamperingMassAssignmentBoundsValidationAndSessionExpiry() throws Exception {
        long ts = System.currentTimeMillis();
        AuthContext userA = registerAndAuthenticate("Victim A", "victim_a_" + ts + "@example.com", "Password@123");
        AuthContext attackerB = registerAndAuthenticate("Attacker B", "attacker_b_" + ts + "@example.com", "Password@123");

        // 1. Mass assignment & privilege escalation attempt during registration
        AuthContext anon = fetchAnonymousCsrf();
        String escalationRegisterJson = """
                {
                  "id": 1,
                  "fullName": "Escalated User",
                  "email": "esc_%d@example.com",
                  "password": "Password@123",
                  "role": "ADMIN",
                  "roles": ["ADMIN", "SUPERUSER"],
                  "passwordHash": "plain_override"
                }
                """.formatted(ts);
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .session(anon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(escalationRegisterJson))
                .andExpect(status().isCreated())
                .andReturn();

        String regBody = regResult.getResponse().getContentAsString();
        Assertions.assertFalse(regBody.contains("ADMIN"));
        Assertions.assertFalse(regBody.contains("passwordHash"));
        Long newUserId = objectMapper.readTree(regBody).get("user").get("id").asLong();
        Assertions.assertNotEquals(1L, newUserId);
        User stored = userRepository.findById(newUserId).orElseThrow();
        Assertions.assertNotEquals("plain_override", stored.getPasswordHash());
        Assertions.assertTrue(stored.getPasswordHash().startsWith("$2"));

        // 2. User ID tampering via query parameter, header, and JSON body on profile update
        String profileTamperJson = """
                {
                  "id": %d,
                  "userId": %d,
                  "fullName": "Attacker New Name",
                  "email": "hijack@example.com",
                  "role": "ADMIN",
                  "passwordHash": "hacked"
                }
                """.formatted(userA.userId(), userA.userId());

        mockMvc.perform(put("/api/users/me?userId=" + userA.userId())
                        .session(attackerB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, attackerB.csrfToken())
                        .header("X-User-Id", String.valueOf(userA.userId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileTamperJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(attackerB.userId()))
                .andExpect(jsonPath("$.fullName").value("Attacker New Name"))
                .andExpect(jsonPath("$.email").value(attackerB.email()));

        // Verify Victim A's profile was untouched
        User victimAfter = userRepository.findById(userA.userId()).orElseThrow();
        Assertions.assertEquals("Victim A", victimAfter.getFullName());

        // 3. User ID tampering and server-controlled field overwrite on autopay creation & update
        String autopayTamperJson = """
                {
                  "id": 999999,
                  "userId": %d,
                  "status": "CANCELLED",
                  "merchantName": "Tampered Sub",
                  "amount": 25.00,
                  "billingCycle": "MONTHLY",
                  "nextPaymentDate": "%s",
                  "paymentMethod": "UPI"
                }
                """.formatted(userA.userId(), LocalDate.now().plusDays(7));

        MvcResult createTamperResult = mockMvc.perform(post("/api/autopays?userId=" + userA.userId())
                        .session(attackerB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, attackerB.csrfToken())
                        .header("X-User-Id", String.valueOf(userA.userId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(autopayTamperJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(attackerB.userId()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        Long attackerAutopayId = objectMapper.readTree(createTamperResult.getResponse().getContentAsString())
                .get("id").asLong();
        Assertions.assertNotEquals(999999L, attackerAutopayId);

        // Attempting to change status via PUT /api/autopays/{id} must not override lifecycle state
        mockMvc.perform(put("/api/autopays/{id}", attackerAutopayId)
                        .session(attackerB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, attackerB.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(autopayTamperJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.userId").value(attackerB.userId()));

        // 4. Input bounds & type-mismatch validation must return 400 (not 500)
        String oversizedMerchant = "M".repeat(300);
        String oversizedAutopayJson = """
                {
                  "merchantName": "%s",
                  "amount": 1234567890.123,
                  "billingCycle": "MONTHLY",
                  "nextPaymentDate": "%s",
                  "paymentMethod": "UPI"
                }
                """.formatted(oversizedMerchant, LocalDate.now().plusDays(5));

        mockMvc.perform(post("/api/autopays")
                        .session(attackerB.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, attackerB.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(oversizedAutopayJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.merchantName").exists())
                .andExpect(jsonPath("$.validationErrors.amount").exists());

        mockMvc.perform(get("/api/autopays/not-a-number").session(attackerB.session()))
                .andExpect(status().isBadRequest());

        // 5. Login, logout, and expired session behavior
        AuthContext anonLogin = fetchAnonymousCsrf();
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .session(anonLogin.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonLogin.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(userA.email(), "Password@123"))))
                .andExpect(status().isOk())
                .andReturn();
        String loginBody = loginResult.getResponse().getContentAsString();
        Assertions.assertFalse(loginBody.contains("passwordHash"));

        MockHttpSession loginSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        String loginCsrf = objectMapper.readTree(loginBody).get("csrfToken").asText();

        // Simulate inactivity expiration
        loginSession.setMaxInactiveInterval(1);
        Thread.sleep(1150L);
        mockMvc.perform(get("/api/users/me").session(loginSession))
                .andExpect(status().isUnauthorized());

        // Logout on active session invalidates session and rejects subsequent access
        mockMvc.perform(post("/api/auth/logout")
                        .session(userA.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, userA.csrfToken()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/autopays").session(userA.session()))
                .andExpect(status().isUnauthorized());
    }
}
