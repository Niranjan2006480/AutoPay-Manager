package com.autopaymanager;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import com.autopaymanager.entity.User;
import com.autopaymanager.repository.ReminderRepository;
import com.autopaymanager.repository.UserRepository;
import com.autopaymanager.service.AutopayService;
import com.autopaymanager.service.ReminderScheduler;
import com.autopaymanager.service.ReminderService;
import com.autopaymanager.service.RestAuthSessionService;
import com.autopaymanager.service.RestCsrfService;
import com.autopaymanager.service.UserService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// @SpringBootTest loads the Spring context; @ActiveProfiles("test") isolates tests to autopay_manager_test.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class FinalQualityVerificationStep8Test {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AutopayService autopayService;

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private ReminderRepository reminderRepository;

    @Autowired
    private RestAuthSessionService restAuthSessionService;

    @Autowired
    private RestCsrfService restCsrfService;

    @Autowired
    private ReminderScheduler reminderScheduler;

    // =========================================================================
    // PART A: AUTHENTICATION TESTING
    // =========================================================================

    @Test
    public void testAuthenticationCompleteFlow() {
        String email = "step8_auth_" + System.currentTimeMillis() + "@test.com";
        String rawPassword = "StrongPassword@123";

        // 1. User registration
        User user = new User();
        user.setFullName("John Doe");
        user.setEmail(email);
        User registered = userService.registerUser(user, rawPassword);
        Assertions.assertNotNull(registered.getId());
        Assertions.assertEquals(email, registered.getEmail());

        // 2. Duplicate email rejection
        User duplicate = new User();
        duplicate.setFullName("Duplicate User");
        duplicate.setEmail(email);
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            userService.registerUser(duplicate, "AnotherPassword@123");
        }, "Registering with duplicate email must throw IllegalArgumentException");

        // 3. Password hashing (BCrypt)
        User storedUser = userRepository.findById(registered.getId()).orElseThrow();
        Assertions.assertNotEquals(rawPassword, storedUser.getPasswordHash(), "Plain password must never be stored");
        Assertions.assertTrue(storedUser.getPasswordHash().startsWith("$2a$") || storedUser.getPasswordHash().startsWith("$2b$") || storedUser.getPasswordHash().startsWith("$2y$"),
                "Password must be hashed with BCrypt format");
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        Assertions.assertTrue(encoder.matches(rawPassword, storedUser.getPasswordHash()), "BCrypt must match raw password");

        // 4. Valid login
        Optional<User> validLogin = userService.authenticateUser(email, rawPassword);
        Assertions.assertTrue(validLogin.isPresent(), "Valid credentials must successfully authenticate");
        Assertions.assertEquals(registered.getId(), validLogin.get().getId());

        // 5. Invalid login
        Optional<User> wrongPasswordLogin = userService.authenticateUser(email, "WrongPassword@999");
        Assertions.assertFalse(wrongPasswordLogin.isPresent(), "Wrong password must fail authentication");

        Optional<User> unknownUserLogin = userService.authenticateUser("nonexistent@domain.com", rawPassword);
        Assertions.assertFalse(unknownUserLogin.isPresent(), "Non-existent user must fail authentication");

        // 6. Session management & logout via HttpSession
        MockHttpServletRequest loginReq = new MockHttpServletRequest();
        String rotatedCsrf = restAuthSessionService.loginUser(loginReq, registered.getId());
        Assertions.assertNotNull(rotatedCsrf);
        Assertions.assertEquals(registered.getId(), restAuthSessionService.getRequiredAuthenticatedUserId(loginReq));
        Assertions.assertTrue(restCsrfService.generateToken().length() > 0);

        MockHttpSession activeSession = (MockHttpSession) loginReq.getSession(false);
        Assertions.assertNotNull(activeSession);
        restAuthSessionService.logout(loginReq);
        Assertions.assertTrue(activeSession.isInvalid(), "Logout must invalidate HttpSession");
    }

    // =========================================================================
    // PART B: AUTOPAY TESTING & MONTHLY EXPENSE CALCULATION
    // =========================================================================

    @Test
    public void testAutopayOperationsAndCalculations() {
        String emailOwner = "step8_owner_" + System.currentTimeMillis() + "@test.com";
        String emailStranger = "step8_stranger_" + System.currentTimeMillis() + "@test.com";

        User u1 = new User();
        u1.setFullName("Autopay Owner");
        u1.setEmail(emailOwner);
        User owner = userService.registerUser(u1, "Pass@123");

        User u2 = new User();
        u2.setFullName("Autopay Stranger");
        u2.setEmail(emailStranger);
        User stranger = userService.registerUser(u2, "Pass@123");

        Long ownerId = owner.getId();
        Long strangerId = stranger.getId();

        // 1. Add Autopay
        Autopay autopay = new Autopay();
        autopay.setMerchantName("Electricity Board");
        autopay.setAmount(new BigDecimal("120.00"));
        autopay.setBillingCycle(BillingCycle.MONTHLY);
        autopay.setNextPaymentDate(LocalDate.now().plusDays(15));
        autopay.setPaymentMethod("Bank Account");

        Autopay created = autopayService.addAutopay(ownerId, autopay);
        Assertions.assertNotNull(created.getId());
        Assertions.assertEquals(AutopayStatus.ACTIVE, created.getStatus());

        // 2. View Autopays
        List<Autopay> ownerList = autopayService.getAutopaysByUserId(ownerId);
        Assertions.assertEquals(1, ownerList.size());
        List<Autopay> strangerList = autopayService.getAutopaysByUserId(strangerId);
        Assertions.assertTrue(strangerList.isEmpty(), "Stranger should see 0 autopays");

        // 3. Edit Autopay
        Autopay updatePayload = new Autopay();
        updatePayload.setMerchantName("City Electricity");
        updatePayload.setAmount(new BigDecimal("135.50"));
        updatePayload.setBillingCycle(BillingCycle.MONTHLY);
        updatePayload.setNextPaymentDate(LocalDate.now().plusDays(20));
        updatePayload.setPaymentMethod("Credit Card");

        // Prevent stranger access
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            autopayService.updateAutopay(created.getId(), strangerId, updatePayload);
        });

        Autopay updated = autopayService.updateAutopay(created.getId(), ownerId, updatePayload);
        Assertions.assertEquals("City Electricity", updated.getMerchantName());
        Assertions.assertEquals(new BigDecimal("135.50"), updated.getAmount());

        // 4. Pause Autopay
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            autopayService.pauseAutopay(created.getId(), strangerId);
        });
        Autopay paused = autopayService.pauseAutopay(created.getId(), ownerId);
        Assertions.assertEquals(AutopayStatus.PAUSED, paused.getStatus());

        // 5. Resume Autopay
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            autopayService.resumeAutopay(created.getId(), strangerId);
        });
        Autopay resumed = autopayService.resumeAutopay(created.getId(), ownerId);
        Assertions.assertEquals(AutopayStatus.ACTIVE, resumed.getStatus());

        // 6. Cancel Autopay
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            autopayService.cancelAutopay(created.getId(), strangerId);
        });
        Autopay cancelled = autopayService.cancelAutopay(created.getId(), ownerId);
        Assertions.assertEquals(AutopayStatus.CANCELLED, cancelled.getStatus());

        // 7. Prevent cancelled autopay reactivation
        Assertions.assertThrows(IllegalStateException.class, () -> {
            autopayService.resumeAutopay(created.getId(), ownerId);
        });
        Assertions.assertThrows(IllegalStateException.class, () -> {
            autopayService.pauseAutopay(created.getId(), ownerId);
        });

        Autopay attemptUpdate = new Autopay();
        attemptUpdate.setMerchantName("Attempted Hack");
        attemptUpdate.setAmount(new BigDecimal("100.00"));
        attemptUpdate.setBillingCycle(BillingCycle.MONTHLY);
        attemptUpdate.setNextPaymentDate(LocalDate.now().plusDays(5));
        attemptUpdate.setPaymentMethod("UPI");
        Assertions.assertThrows(IllegalStateException.class, () -> {
            autopayService.updateAutopay(created.getId(), ownerId, attemptUpdate);
        });

        // 8. Verify Monthly Recurring Calculation across multiple billing cycles
        // Create 4 active autopays:
        // Monthly: $100.00 -> 100.00
        Autopay a1 = new Autopay();
        a1.setMerchantName("Monthly Sub");
        a1.setAmount(new BigDecimal("100.00"));
        a1.setBillingCycle(BillingCycle.MONTHLY);
        a1.setNextPaymentDate(LocalDate.now().plusDays(10));
        a1.setPaymentMethod("UPI");
        autopayService.addAutopay(ownerId, a1);

        // Weekly: $25.00 -> 25 * 52 / 12 = 108.3333... -> 108.33
        Autopay a2 = new Autopay();
        a2.setMerchantName("Weekly Sub");
        a2.setAmount(new BigDecimal("25.00"));
        a2.setBillingCycle(BillingCycle.WEEKLY);
        a2.setNextPaymentDate(LocalDate.now().plusDays(10));
        a2.setPaymentMethod("UPI");
        autopayService.addAutopay(ownerId, a2);

        // Quarterly: $90.00 -> 90 / 3 = 30.00
        Autopay a3 = new Autopay();
        a3.setMerchantName("Quarterly Sub");
        a3.setAmount(new BigDecimal("90.00"));
        a3.setBillingCycle(BillingCycle.QUARTERLY);
        a3.setNextPaymentDate(LocalDate.now().plusDays(10));
        a3.setPaymentMethod("UPI");
        autopayService.addAutopay(ownerId, a3);

        // Yearly: $120.00 -> 120 / 12 = 10.00
        Autopay a4 = new Autopay();
        a4.setMerchantName("Yearly Sub");
        a4.setAmount(new BigDecimal("120.00"));
        a4.setBillingCycle(BillingCycle.YEARLY);
        a4.setNextPaymentDate(LocalDate.now().plusDays(10));
        a4.setPaymentMethod("UPI");
        autopayService.addAutopay(ownerId, a4);

        // Total = 100.00 + 108.33 + 30.00 + 10.00 = 248.33
        BigDecimal total = autopayService.calculateMonthlyRecurringTotal(ownerId);
        Assertions.assertEquals(new BigDecimal("248.33"), total, "Monthly recurring total must accurately convert weekly, quarterly, and yearly subscriptions");
    }

    // =========================================================================
    // PART C: REMINDER TESTING & SCHEDULER TIMEZONE VERIFICATION
    // =========================================================================

    @Test
    public void testReminderRulesAndSchedulerTimezone() throws NoSuchMethodException {
        String email = "step8_reminder_" + System.currentTimeMillis() + "@test.com";
        User user = new User();
        user.setFullName("Reminder Tester");
        user.setEmail(email);
        User savedUser = userService.registerUser(user, "Pass@123");
        Long userId = savedUser.getId();

        // 1. Three default reminders created for payment 10 days out
        Autopay ap = new Autopay();
        ap.setMerchantName("Broadband Fiber");
        ap.setAmount(new BigDecimal("50.00"));
        ap.setBillingCycle(BillingCycle.MONTHLY);
        ap.setNextPaymentDate(LocalDate.now().plusDays(10));
        ap.setPaymentMethod("UPI");
        Autopay created = autopayService.addAutopay(userId, ap);

        List<Reminder> reminders = reminderService.getRemindersByAutopayId(created.getId());
        Assertions.assertEquals(3, reminders.size(), "Three default reminders (7, 1, 0 days before) should be created");

        // 2. Past reminders are not generated:
        // Next payment tomorrow (1 day out): 7 days before is 6 days ago (in past), so only 1 day before (today) and 0 days (tomorrow)
        Autopay apTomorrow = new Autopay();
        apTomorrow.setMerchantName("Tomorrow Debit");
        apTomorrow.setAmount(new BigDecimal("15.00"));
        apTomorrow.setBillingCycle(BillingCycle.MONTHLY);
        apTomorrow.setNextPaymentDate(LocalDate.now().plusDays(1));
        apTomorrow.setPaymentMethod("UPI");
        Autopay createdTomorrow = autopayService.addAutopay(userId, apTomorrow);

        List<Reminder> tomorrowReminders = reminderService.getRemindersByAutopayId(createdTomorrow.getId());
        Assertions.assertEquals(2, tomorrowReminders.size(), "Past reminder dates must not be created");
        Assertions.assertTrue(tomorrowReminders.stream().noneMatch(r -> r.getReminderDate().isBefore(LocalDate.now())));

        // 3. Duplicate reminders prevented
        List<Reminder> duplicateAttempt = reminderService.createDefaultReminders(created);
        Assertions.assertTrue(duplicateAttempt.isEmpty(), "Duplicate reminders must not be created");

        // 4. Pausing cancels pending reminders
        autopayService.pauseAutopay(created.getId(), userId);
        List<Reminder> afterPause = reminderService.getRemindersByAutopayId(created.getId());
        Assertions.assertTrue(afterPause.stream().allMatch(r -> r.getReminderStatus() == ReminderStatus.CANCELLED),
                "All reminders must be cancelled when autopay is paused");

        // 5. Resuming creates fresh reminders
        autopayService.resumeAutopay(created.getId(), userId);
        List<Reminder> afterResume = reminderService.getRemindersByAutopayId(created.getId());
        Assertions.assertTrue(afterResume.stream().anyMatch(r -> r.getReminderStatus() == ReminderStatus.PENDING),
                "Fresh reminders must be generated when autopay is resumed");

        // 6. Cancelling prevents further reminders
        autopayService.cancelAutopay(created.getId(), userId);
        List<Reminder> afterCancel = reminderService.getRemindersByAutopayId(created.getId());
        Assertions.assertTrue(afterCancel.stream().allMatch(r -> r.getReminderStatus() == ReminderStatus.CANCELLED),
                "All reminders must be cancelled when autopay is cancelled");

        // 7. Verify ReminderScheduler uses Asia/Kolkata timezone
        Method scheduledMethod = ReminderScheduler.class.getMethod("runScheduledReminderCheck");
        Scheduled scheduledAnnotation = scheduledMethod.getAnnotation(Scheduled.class);
        Assertions.assertNotNull(scheduledAnnotation, "@Scheduled annotation must be present on ReminderScheduler method");
        Assertions.assertEquals("Asia/Kolkata", scheduledAnnotation.zone(), "Scheduler must explicitly configure zone='Asia/Kolkata'");
        Assertions.assertEquals("0 0 9 * * *", scheduledAnnotation.cron(), "Scheduler must run every day at 9:00 AM");
    }
}
