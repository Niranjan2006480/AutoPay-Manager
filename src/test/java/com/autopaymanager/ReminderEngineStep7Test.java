package com.autopaymanager;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import com.autopaymanager.entity.User;
import com.autopaymanager.repository.ReminderRepository;
import com.autopaymanager.service.AutopayService;
import com.autopaymanager.service.ReminderScheduler;
import com.autopaymanager.service.ReminderService;
import com.autopaymanager.service.UserService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// @SpringBootTest loads the Spring context; @ActiveProfiles("test") isolates tests to autopay_manager_test.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class ReminderEngineStep7Test {

    @Autowired
    private UserService userService;

    @Autowired
    private AutopayService autopayService;

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private ReminderRepository reminderRepository;

    @Autowired
    private ReminderScheduler reminderScheduler;

    @Test
    public void testReminderSchedulerBeanExists() {
        Assertions.assertNotNull(reminderScheduler, "ReminderScheduler bean should be registered in context");
    }

    @Test
    public void testReminderEngineProcessingAndUserFiltering() {
        // 1. Create two test users
        String emailOwner = "step7_owner_" + System.currentTimeMillis() + "@reminder.com";
        String emailOther = "step7_other_" + System.currentTimeMillis() + "@reminder.com";

        User u1 = new User();
        u1.setFullName("Reminder Owner");
        u1.setEmail(emailOwner);
        User owner = userService.registerUser(u1, "Password@123");

        User u2 = new User();
        u2.setFullName("Other User");
        u2.setEmail(emailOther);
        User other = userService.registerUser(u2, "Password@123");

        Long ownerId = owner.getId();
        Long otherId = other.getId();

        // 2. Create Active Autopay for Owner
        Autopay autopayActive = new Autopay();
        autopayActive.setMerchantName("Spotify Premium");
        autopayActive.setAmount(new BigDecimal("11.99"));
        autopayActive.setBillingCycle(BillingCycle.MONTHLY);
        autopayActive.setNextPaymentDate(LocalDate.now().plusDays(10));
        autopayActive.setPaymentMethod("Credit Card");
        Autopay savedActive = autopayService.addAutopay(ownerId, autopayActive);

        // 3. Create Paused Autopay for Owner
        Autopay autopayPaused = new Autopay();
        autopayPaused.setMerchantName("Gym Membership");
        autopayPaused.setAmount(new BigDecimal("49.99"));
        autopayPaused.setBillingCycle(BillingCycle.MONTHLY);
        autopayPaused.setNextPaymentDate(LocalDate.now().plusDays(5));
        autopayPaused.setPaymentMethod("Debit Card");
        Autopay savedPaused = autopayService.addAutopay(ownerId, autopayPaused);
        autopayService.pauseAutopay(savedPaused.getId(), ownerId);

        // 4. Create an Autopay for Other User
        Autopay autopayOther = new Autopay();
        autopayOther.setMerchantName("Cloud Storage");
        autopayOther.setAmount(new BigDecimal("2.99"));
        autopayOther.setBillingCycle(BillingCycle.MONTHLY);
        autopayOther.setNextPaymentDate(LocalDate.now().plusDays(7));
        autopayOther.setPaymentMethod("UPI");
        Autopay savedOther = autopayService.addAutopay(otherId, autopayOther);

        // 5. Verify User Isolation in Reminders
        List<Reminder> ownerReminders = reminderService.getRemindersByUserId(ownerId);
        List<Reminder> otherReminders = reminderService.getRemindersByUserId(otherId);

        Assertions.assertFalse(ownerReminders.isEmpty(), "Owner should have reminders");
        Assertions.assertFalse(otherReminders.isEmpty(), "Other should have reminders");

        // Verify none of owner's reminders belong to other user
        boolean leakInOwner = ownerReminders.stream()
                .anyMatch(r -> r.getAutopay().getUser().getId().equals(otherId));
        Assertions.assertFalse(leakInOwner, "Owner's reminder list must not contain other user's reminders");

        boolean leakInOther = otherReminders.stream()
                .anyMatch(r -> r.getAutopay().getUser().getId().equals(ownerId));
        Assertions.assertFalse(leakInOther, "Other user's reminder list must not contain owner's reminders");

        // 6. Test processDueReminders logic
        // Create an explicit due reminder (date = today, status = PENDING) for ACTIVE autopay
        Reminder activeRem = new Reminder();
        activeRem.setAutopay(savedActive);
        activeRem.setReminderDate(LocalDate.now());
        activeRem.setDaysBefore(0);
        activeRem.setReminderStatus(ReminderStatus.PENDING);
        Reminder savedDueActive = reminderRepository.save(activeRem);
        final Long dueActiveReminderId = savedDueActive.getId();

        // Create an explicit due reminder (date = yesterday, status = PENDING) for PAUSED autopay
        Reminder pausedRem = new Reminder();
        pausedRem.setAutopay(savedPaused);
        pausedRem.setReminderDate(LocalDate.now().minusDays(1));
        pausedRem.setDaysBefore(1);
        pausedRem.setReminderStatus(ReminderStatus.PENDING);
        Reminder savedDuePaused = reminderRepository.save(pausedRem);
        final Long duePausedReminderId = savedDuePaused.getId();

        // Execute reminder processing engine
        reminderScheduler.runScheduledReminderCheck();

        // 7. Verify Results:
        // - Active autopay's due reminder should now be SENT
        Reminder processedActive = reminderRepository.findById(dueActiveReminderId).orElseThrow();
        Assertions.assertEquals(ReminderStatus.SENT, processedActive.getReminderStatus(),
                "Active autopay's due reminder must be marked SENT");

        // - Paused autopay's due reminder should now be CANCELLED
        Reminder processedPaused = reminderRepository.findById(duePausedReminderId).orElseThrow();
        Assertions.assertEquals(ReminderStatus.CANCELLED, processedPaused.getReminderStatus(),
                "Paused autopay's due reminder must be marked CANCELLED");

        // 8. Verify Idempotence: Running processDueReminders again must not reprocess or alter already SENT/CANCELLED reminders
        List<Reminder> secondRun = reminderService.processDueReminders();
        boolean anyDuePendingRemains = reminderRepository
                .findByReminderDateLessThanEqualAndReminderStatusOrderByReminderDateAsc(LocalDate.now(), ReminderStatus.PENDING)
                .stream().anyMatch(r -> r.getId().equals(dueActiveReminderId) || r.getId().equals(duePausedReminderId));
        Assertions.assertFalse(anyDuePendingRemains, "Processed reminders must not be processed again");

        // 9. Verify Dashboard Summary metrics for Owner
        List<Autopay> activeAutopays = autopayService.getActiveAutopaysByUserId(ownerId);
        Assertions.assertEquals(1, activeAutopays.size(), "Owner should have 1 active autopay");

        BigDecimal monthlyTotal = autopayService.calculateMonthlyRecurringTotal(ownerId);
        Assertions.assertEquals(new BigDecimal("11.99"), monthlyTotal, "Monthly recurring total should equal active autopay amount");

        long pendingRemindersCount = reminderService.getPendingRemindersCountByUserId(ownerId);
        Assertions.assertTrue(pendingRemindersCount >= 1, "Owner should have pending reminders for active autopay");
    }
}
