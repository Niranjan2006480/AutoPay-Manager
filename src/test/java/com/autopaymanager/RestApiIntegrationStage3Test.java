package com.autopaymanager;

import com.autopaymanager.dto.request.CreateAutopayRequest;
import com.autopaymanager.dto.request.LoginRequest;
import com.autopaymanager.dto.request.RegisterRequest;
import com.autopaymanager.dto.request.UpdateAutopayRequest;
import com.autopaymanager.dto.request.UpdateUserProfileRequest;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.PaymentTransaction;
import com.autopaymanager.entity.TransactionStatus;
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
 * Integration tests verifying all Stage 3 REST API endpoints, validation rules,
 * session authentication, ownership enforcement, and centralized exception handling
 * against the isolated autopay_manager_test database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class RestApiIntegrationStage3Test {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentTransactionService paymentTransactionService;

    private record SessionWithCsrf(MockHttpSession session, String csrfToken) {
    }

    private SessionWithCsrf fetchAnonymousCsrf() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        String token = objectMapper.readTree(csrfResult.getResponse().getContentAsString())
                .get("csrfToken").asText();
        return new SessionWithCsrf(session, token);
    }

    private SessionWithCsrf registerAndLoginSession(String fullName, String email, String password) throws Exception {
        SessionWithCsrf anon = fetchAnonymousCsrf();
        RegisterRequest registerRequest = new RegisterRequest(fullName, email, password);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .session(anon.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anon.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) result.getRequest().getSession(false);
        String rotatedToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("csrfToken").asText();
        return new SessionWithCsrf(authSession, rotatedToken);
    }

    @Test
    public void testAuthProfileValidationAndSessionRevocation() throws Exception {
        String email = "rest_user_" + System.currentTimeMillis() + "@example.com";
        String password = "Password@123";

        // 1. Validation failure on registration
        SessionWithCsrf anonInvalid = fetchAnonymousCsrf();
        RegisterRequest invalidRegister = new RegisterRequest("", "not-an-email", "");
        mockMvc.perform(post("/api/auth/register")
                        .session(anonInvalid.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonInvalid.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRegister)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.fullName").exists())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());

        // 2. Unauthenticated access to /api/users/me must fail with 401
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());

        // 3. Successful registration
        registerAndLoginSession("Alice Tester", email, password);

        // 4. Duplicate registration must return 409 Conflict
        SessionWithCsrf anonDup = fetchAnonymousCsrf();
        RegisterRequest duplicate = new RegisterRequest("Alice Clone", email, password);
        mockMvc.perform(post("/api/auth/register")
                        .session(anonDup.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonDup.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict());

        // 5. Invalid login must return 401
        SessionWithCsrf anonWrong = fetchAnonymousCsrf();
        LoginRequest wrongLogin = new LoginRequest(email, "WrongPass@999");
        mockMvc.perform(post("/api/auth/login")
                        .session(anonWrong.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonWrong.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongLogin)))
                .andExpect(status().isUnauthorized());

        // 6. Valid login returns user without passwordHash and creates fresh session with rotated CSRF token
        SessionWithCsrf anonLogin = fetchAnonymousCsrf();
        LoginRequest validLogin = new LoginRequest(email, password);
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .session(anonLogin.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonLogin.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        String csrfToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("csrfToken").asText();
        Assertions.assertNotNull(session);

        // 7. Retrieve profile
        mockMvc.perform(get("/api/users/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Alice Tester"))
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // 8. Profile update validation failure
        UpdateUserProfileRequest blankProfile = new UpdateUserProfileRequest("   ");
        mockMvc.perform(put("/api/users/me")
                        .session(session)
                        .header(RestCsrfService.CSRF_HEADER_NAME, csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blankProfile)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.fullName").exists());

        // 9. Successful profile update (modifies only fullName)
        UpdateUserProfileRequest updateProfile = new UpdateUserProfileRequest("Alice Updated");
        mockMvc.perform(put("/api/users/me")
                        .session(session)
                        .header(RestCsrfService.CSRF_HEADER_NAME, csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateProfile)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Alice Updated"))
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // 10. Logout invalidates the session
        mockMvc.perform(post("/api/auth/logout")
                        .session(session)
                        .header(RestCsrfService.CSRF_HEADER_NAME, csrfToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void testAutopayLifecycleSummaryOwnershipAndValidation() throws Exception {
        long ts = System.currentTimeMillis();
        SessionWithCsrf ownerAuth = registerAndLoginSession("Owner User", "owner_" + ts + "@example.com", "Pass@123");
        SessionWithCsrf strangerAuth = registerAndLoginSession("Stranger User", "stranger_" + ts + "@example.com", "Pass@123");

        // 1. Validation failure on create autopay
        CreateAutopayRequest invalidAutopay = new CreateAutopayRequest();
        invalidAutopay.setMerchantName("");
        invalidAutopay.setAmount(new BigDecimal("-5.00"));
        mockMvc.perform(post("/api/autopays")
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidAutopay)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.merchantName").exists())
                .andExpect(jsonPath("$.validationErrors.amount").exists())
                .andExpect(jsonPath("$.validationErrors.billingCycle").exists());

        // 2. Create autopay
        CreateAutopayRequest createReq = new CreateAutopayRequest();
        createReq.setMerchantName("Netflix");
        createReq.setAmount(new BigDecimal("19.99"));
        createReq.setBillingCycle(BillingCycle.MONTHLY);
        createReq.setNextPaymentDate(LocalDate.now().plusDays(10));
        createReq.setPaymentMethod("Credit Card");

        MvcResult createResult = mockMvc.perform(post("/api/autopays")
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.merchantName").value("Netflix"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
        Long autopayId = createdNode.get("id").asLong();

        // 3. Get all autopays & get by ID
        mockMvc.perform(get("/api/autopays").session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(autopayId));

        mockMvc.perform(get("/api/autopays/{id}", autopayId).session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.merchantName").value("Netflix"));

        // Stranger sees 0 autopays and gets 403 on direct access
        mockMvc.perform(get("/api/autopays").session(strangerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/autopays/{id}", autopayId).session(strangerAuth.session()))
                .andExpect(status().isForbidden());

        // 4. Missing autopay returns 404
        mockMvc.perform(get("/api/autopays/{id}", 999999L).session(ownerAuth.session()))
                .andExpect(status().isNotFound());

        // 5. Update autopay
        UpdateAutopayRequest updateReq = new UpdateAutopayRequest();
        updateReq.setMerchantName("Netflix Ultra");
        updateReq.setAmount(new BigDecimal("24.00"));
        updateReq.setBillingCycle(BillingCycle.MONTHLY);
        updateReq.setNextPaymentDate(LocalDate.now().plusDays(12));
        updateReq.setPaymentMethod("UPI");

        mockMvc.perform(put("/api/autopays/{id}", autopayId)
                        .session(strangerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, strangerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/autopays/{id}", autopayId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.merchantName").value("Netflix Ultra"))
                .andExpect(jsonPath("$.amount").value(24.00));

        // 6. Summary endpoint reuses recurring total and dashboard metrics
        mockMvc.perform(get("/api/autopays/summary").session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeAutopaysCount").value(1))
                .andExpect(jsonPath("$.monthlyRecurringTotal").value(24.00))
                .andExpect(jsonPath("$.upcomingPaymentsCount").value(1))
                .andExpect(jsonPath("$.pendingRemindersCount").value(3));

        // 7. Pause & Resume (with ownership checks)
        mockMvc.perform(patch("/api/autopays/{id}/pause", autopayId)
                        .session(strangerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, strangerAuth.csrfToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/autopays/{id}/pause", autopayId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(patch("/api/autopays/{id}/resume", autopayId)
                        .session(strangerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, strangerAuth.csrfToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/autopays/{id}/resume", autopayId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 8. Delete performs permanent CANCELLED state (not SQL deletion)
        mockMvc.perform(delete("/api/autopays/{id}", autopayId)
                        .session(strangerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, strangerAuth.csrfToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/autopays/{id}", autopayId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Record still exists and cannot be resumed
        mockMvc.perform(get("/api/autopays/{id}", autopayId).session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(patch("/api/autopays/{id}/resume", autopayId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isConflict());
    }

    @Test
    public void testTransactionsAndRemindersOwnershipAndLifecycle() throws Exception {
        long ts = System.currentTimeMillis();
        SessionWithCsrf ownerAuth = registerAndLoginSession("Tx Owner", "tx_owner_" + ts + "@example.com", "Pass@123");
        SessionWithCsrf strangerAuth = registerAndLoginSession("Tx Stranger", "tx_stranger_" + ts + "@example.com", "Pass@123");

        // Create autopay for owner
        CreateAutopayRequest createReq = new CreateAutopayRequest();
        createReq.setMerchantName("Cloud Fiber");
        createReq.setAmount(new BigDecimal("45.00"));
        createReq.setBillingCycle(BillingCycle.MONTHLY);
        createReq.setNextPaymentDate(LocalDate.now().plusDays(10));
        createReq.setPaymentMethod("Bank Account");

        MvcResult createResult = mockMvc.perform(post("/api/autopays")
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdAutopay = objectMapper.readTree(createResult.getResponse().getContentAsString());
        Long autopayId = createdAutopay.get("id").asLong();
        Long ownerId = createdAutopay.get("userId").asLong();

        // Seed a transaction using existing PaymentTransactionService
        PaymentTransaction tx = new PaymentTransaction();
        tx.setAmount(new BigDecimal("45.00"));
        tx.setTransactionDate(LocalDate.now());
        tx.setTransactionStatus(TransactionStatus.SUCCESSFUL);
        tx.setTransactionReference("TXN-STAGE3-" + ts);
        PaymentTransaction savedTx = paymentTransactionService.addTransaction(autopayId, ownerId, tx);

        // 1. Transaction retrieval (owner succeeds, stranger gets 403, missing gets 404)
        mockMvc.perform(get("/api/transactions/autopay/{autopayId}", autopayId).session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].transactionReference").value("TXN-STAGE3-" + ts))
                .andExpect(jsonPath("$[0].merchantName").value("Cloud Fiber"));

        mockMvc.perform(get("/api/transactions/{txId}", savedTx.getId()).session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(savedTx.getId()))
                .andExpect(jsonPath("$.amount").value(45.00));

        mockMvc.perform(get("/api/transactions/autopay/{autopayId}", autopayId).session(strangerAuth.session()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/transactions/{txId}", savedTx.getId()).session(strangerAuth.session()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/transactions/{txId}", 999999L).session(ownerAuth.session()))
                .andExpect(status().isNotFound());

        // 2. Reminder retrieval & status updates
        MvcResult remindersResult = mockMvc.perform(get("/api/reminders").session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn();

        JsonNode remindersArray = objectMapper.readTree(remindersResult.getResponse().getContentAsString());
        Long firstReminderId = remindersArray.get(0).get("id").asLong();
        Long secondReminderId = remindersArray.get(1).get("id").asLong();

        // Stranger cannot read or modify owner's reminders
        mockMvc.perform(get("/api/reminders/autopay/{autopayId}", autopayId).session(strangerAuth.session()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/reminders/{id}/sent", firstReminderId)
                        .session(strangerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, strangerAuth.csrfToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/reminders/{id}/cancel", secondReminderId)
                        .session(strangerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, strangerAuth.csrfToken()))
                .andExpect(status().isForbidden());

        // Owner marks first reminder SENT; SENT history cannot then be cancelled
        mockMvc.perform(patch("/api/reminders/{id}/sent", firstReminderId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reminderStatus").value("SENT"));

        mockMvc.perform(patch("/api/reminders/{id}/cancel", firstReminderId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isConflict());

        // Owner cancels second PENDING reminder; CANCELLED reminder cannot then be marked SENT
        mockMvc.perform(patch("/api/reminders/{id}/cancel", secondReminderId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reminderStatus").value("CANCELLED"));

        mockMvc.perform(patch("/api/reminders/{id}/sent", secondReminderId)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isConflict());

        // Missing reminder returns 404
        mockMvc.perform(patch("/api/reminders/{id}/sent", 999999L)
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testTransactionCreateAndUserListEndpointsPreserveNextPaymentDate() throws Exception {
        long ts = System.currentTimeMillis();
        SessionWithCsrf ownerAuth = registerAndLoginSession("Pay Owner", "pay_owner_" + ts + "@example.com", "Pass@123");
        SessionWithCsrf strangerAuth = registerAndLoginSession("Pay Stranger", "pay_stranger_" + ts + "@example.com", "Pass@123");

        LocalDate initialNextDate = LocalDate.now().plusDays(15);
        CreateAutopayRequest createReq = new CreateAutopayRequest();
        createReq.setMerchantName("JioFiber Home");
        createReq.setAmount(new BigDecimal("999.00"));
        createReq.setBillingCycle(BillingCycle.MONTHLY);
        createReq.setNextPaymentDate(initialNextDate);
        createReq.setPaymentMethod("UPI");

        MvcResult createResult = mockMvc.perform(post("/api/autopays")
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn();

        Long autopayId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // 1. Unauthenticated / missing CSRF rejected
        mockMvc.perform(get("/api/transactions")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/transactions")
                        .session(ownerAuth.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        // 2. Stranger cannot record a transaction on owner's autopay (403)
        String strangerTxJson = """
                {
                  "autopayId": %d,
                  "amount": 999.00,
                  "transactionDate": "%s",
                  "transactionStatus": "SUCCESSFUL",
                  "transactionReference": "TXN-STRANGER-%d"
                }
                """.formatted(autopayId, LocalDate.now(), ts);
        mockMvc.perform(post("/api/transactions")
                        .session(strangerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, strangerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(strangerTxJson))
                .andExpect(status().isForbidden());

        // 3. FAILED transaction does NOT update lastPaymentDate
        LocalDate failedDate = LocalDate.now().minusDays(2);
        String failedTxJson = """
                {
                  "autopayId": %d,
                  "amount": 999.00,
                  "transactionDate": "%s",
                  "transactionStatus": "FAILED",
                  "transactionReference": "TXN-FAIL-%d"
                }
                """.formatted(autopayId, failedDate, ts);
        mockMvc.perform(post("/api/transactions")
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(failedTxJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionStatus").value("FAILED"));

        mockMvc.perform(get("/api/autopays/{id}", autopayId).session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastPaymentDate").isEmpty())
                .andExpect(jsonPath("$.nextPaymentDate").value(initialNextDate.toString()));

        // 4. SUCCESSFUL transaction updates ONLY lastPaymentDate and leaves nextPaymentDate unchanged
        LocalDate paidDate = LocalDate.now();
        String successTxJson = """
                {
                  "autopayId": %d,
                  "amount": 999.00,
                  "transactionDate": "%s",
                  "transactionStatus": "SUCCESSFUL",
                  "transactionReference": "TXN-OK-%d"
                }
                """.formatted(autopayId, paidDate, ts);
        mockMvc.perform(post("/api/transactions")
                        .session(ownerAuth.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, ownerAuth.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(successTxJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.merchantName").value("JioFiber Home"))
                .andExpect(jsonPath("$.transactionStatus").value("SUCCESSFUL"));

        mockMvc.perform(get("/api/autopays/{id}", autopayId).session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastPaymentDate").value(paidDate.toString()))
                .andExpect(jsonPath("$.nextPaymentDate").value(initialNextDate.toString()));

        // 5. GET /api/transactions returns both transactions for owner and 0 for stranger
        mockMvc.perform(get("/api/transactions").session(ownerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/transactions").session(strangerAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
