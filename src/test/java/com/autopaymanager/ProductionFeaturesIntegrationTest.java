package com.autopaymanager;

import com.autopaymanager.dto.request.ChangePasswordRequest;
import com.autopaymanager.dto.request.CreateAutopayRequest;
import com.autopaymanager.dto.request.FreeTrialRequest;
import com.autopaymanager.dto.request.LoginRequest;
import com.autopaymanager.dto.request.RegisterRequest;
import com.autopaymanager.dto.request.UpdateAutopayRequest;
import com.autopaymanager.dto.request.UpdatePreferenceRequest;
import com.autopaymanager.dto.request.UpdateTransactionRequest;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.TransactionStatus;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class ProductionFeaturesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record AuthCtx(MockHttpSession session, String csrf) {}

    private AuthCtx register(String name, String email, String password) throws Exception {
        MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession anon = (MockHttpSession) csrfRes.getRequest().getSession(false);
        String anonToken = objectMapper.readTree(csrfRes.getResponse().getContentAsString()).get("csrfToken").asText();

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .session(anon)
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(name, email, password))))
                .andExpect(status().isCreated())
                .andReturn();
        MockHttpSession session = (MockHttpSession) regRes.getRequest().getSession(false);
        String token = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("csrfToken").asText();
        return new AuthCtx(session, token);
    }

    @Test
    public void testPasswordPreferencesPriceHistoryTrialsTransactionsAnalyticsAndIsolation() throws Exception {
        long ts = System.currentTimeMillis();
        AuthCtx owner = register("Owner Pro", "pro_owner_" + ts + "@test.com", "OldPass@123");
        AuthCtx other = register("Other User", "pro_other_" + ts + "@test.com", "OtherPass@123");

        // 1. Change password
        mockMvc.perform(post("/api/users/change-password")
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangePasswordRequest("Wrong@123", "NewPass@456"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/users/change-password")
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangePasswordRequest("OldPass@123", "NewPass@456"))))
                .andExpect(status().isOk());

        // Login with new password succeeds
        MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf")).andReturn();
        MockHttpSession anon = (MockHttpSession) csrfRes.getRequest().getSession(false);
        String anonToken = objectMapper.readTree(csrfRes.getResponse().getContentAsString()).get("csrfToken").asText();
        mockMvc.perform(post("/api/auth/login")
                        .session(anon)
                        .header(RestCsrfService.CSRF_HEADER_NAME, anonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("pro_owner_" + ts + "@test.com", "NewPass@456"))))
                .andExpect(status().isOk());

        // 2. Preferences update (custom reminder intervals 7,3,1,0)
        UpdatePreferenceRequest prefReq = new UpdatePreferenceRequest();
        prefReq.setReminderDaysCsv("7,3,1,0");
        prefReq.setDefaultCurrency("INR");
        prefReq.setTimezoneId("Asia/Kolkata");
        prefReq.setHighSpendThreshold(new BigDecimal("500.00"));
        prefReq.setInAppNotificationsEnabled(true);
        prefReq.setOverdueAlertsEnabled(true);
        prefReq.setTrialRemindersEnabled(true);
        mockMvc.perform(put("/api/preferences")
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(prefReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reminderDaysCsv").value("7,3,1,0"));

        // 3. Create subscription & verify price history on amount change
        CreateAutopayRequest apReq = new CreateAutopayRequest();
        apReq.setMerchantName("StreamFlix");
        apReq.setCategory("Entertainment");
        apReq.setAmount(new BigDecimal("499.00"));
        apReq.setCurrency("INR");
        apReq.setBillingCycle(BillingCycle.MONTHLY);
        apReq.setNextPaymentDate(LocalDate.now().plusDays(10));
        apReq.setPaymentMethod("UPI");
        MvcResult apRes = mockMvc.perform(post("/api/autopays")
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(apReq)))
                .andExpect(status().isCreated())
                .andReturn();
        Long apId = objectMapper.readTree(apRes.getResponse().getContentAsString()).get("id").asLong();

        // Update price 499 -> 649
        UpdateAutopayRequest updReq = new UpdateAutopayRequest();
        updReq.setMerchantName("StreamFlix");
        updReq.setCategory("Entertainment");
        updReq.setAmount(new BigDecimal("649.00"));
        updReq.setCurrency("INR");
        updReq.setBillingCycle(BillingCycle.MONTHLY);
        updReq.setNextPaymentDate(LocalDate.now().plusDays(10));
        updReq.setPaymentMethod("UPI");
        mockMvc.perform(put("/api/autopays/{id}", apId)
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updReq)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/autopays/{id}/price-history", apId).session(owner.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].previousAmount").value(499.00))
                .andExpect(jsonPath("$[0].newAmount").value(649.00));

        // Isolation: other user cannot view owner's price history
        mockMvc.perform(get("/api/autopays/{id}/price-history", apId).session(other.session()))
                .andExpect(status().isForbidden());

        // 4. Reminders: verify snooze, read, unread
        MvcResult remRes = mockMvc.perform(get("/api/reminders/autopay/{id}", apId).session(owner.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4)) // 7, 3, 1, 0
                .andReturn();
        Long firstRemId = objectMapper.readTree(remRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        mockMvc.perform(patch("/api/reminders/{id}/read", firstRemId)
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isRead").value(true));

        mockMvc.perform(patch("/api/reminders/{id}/snooze", firstRemId)
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"snoozeDays\": 2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reminderStatus").value("SNOOZED"));

        // 5. Transaction create, edit (REFUNDED), CSV export
        String txBody = """
                {
                  "autopayId": %d,
                  "amount": 649.00,
                  "transactionDate": "%s",
                  "transactionStatus": "SUCCESSFUL",
                  "transactionReference": "TXN-PRO-1",
                  "description": "=cmd|danger"
                }
                """.formatted(apId, LocalDate.now());
        MvcResult txRes = mockMvc.perform(post("/api/transactions")
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(txBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.manualEntry").value(true))
                .andReturn();
        Long txId = objectMapper.readTree(txRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult csvRes = mockMvc.perform(get("/api/transactions/export").session(owner.session()))
                .andExpect(status().isOk())
                .andReturn();
        String csvText = csvRes.getResponse().getContentAsString();
        Assertions.assertTrue(csvText.contains("'=cmd|danger"), "CSV export must neutralize formula injection");

        UpdateTransactionRequest txUpd = new UpdateTransactionRequest();
        txUpd.setAmount(new BigDecimal("649.00"));
        txUpd.setTransactionDate(LocalDate.now());
        txUpd.setTransactionStatus(TransactionStatus.REFUNDED);
        txUpd.setTransactionReference("TXN-PRO-1");
        txUpd.setDescription("Refunded");
        mockMvc.perform(put("/api/transactions/{id}", txId)
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(txUpd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionStatus").value("REFUNDED"));

        // 6. Free trial CRUD + convert to subscription
        FreeTrialRequest trialReq = new FreeTrialRequest();
        trialReq.setMerchantName("CloudDrive Pro");
        trialReq.setCategory("Cloud & SaaS");
        trialReq.setTrialStartDate(LocalDate.now());
        trialReq.setDurationDays(5);
        trialReq.setFirstPaidAmount(new BigDecimal("199.00"));
        trialReq.setCurrency("INR");
        trialReq.setBillingCycle(BillingCycle.MONTHLY);
        trialReq.setPaymentMethod("Credit Card");
        MvcResult trialRes = mockMvc.perform(post("/api/trials")
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(trialReq)))
                .andExpect(status().isCreated())
                .andReturn();
        Long trialId = objectMapper.readTree(trialRes.getResponse().getContentAsString()).get("id").asLong();

        // Isolation check on trial
        mockMvc.perform(delete("/api/trials/{id}", trialId)
                        .session(other.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, other.csrf()))
                .andExpect(status().isForbidden());

        // 7. Analytics & Insights (expects HIGH_EXPENDITURE, PRICE_INCREASE, EXPIRING_TRIAL)
        mockMvc.perform(get("/api/analytics/dashboard").session(owner.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSubscriptions").value(1))
                .andExpect(jsonPath("$.activeTrialsCount").value(1))
                .andExpect(jsonPath("$.monthlyRecurringTotal").value(649.00))
                .andExpect(jsonPath("$.yearlyProjectedTotal").value(7788.00));

        MvcResult insightsRes = mockMvc.perform(get("/api/insights").session(owner.session()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode insightsJson = objectMapper.readTree(insightsRes.getResponse().getContentAsString());
        Assertions.assertTrue(insightsJson.size() >= 3, "Should produce high-spend, price-increase, and expiring-trial insights");

        // Convert trial to subscription
        mockMvc.perform(post("/api/trials/{id}/convert", trialId)
                        .session(owner.session())
                        .header(RestCsrfService.CSRF_HEADER_NAME, owner.csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.merchantName").value("CloudDrive Pro"));
    }
}
