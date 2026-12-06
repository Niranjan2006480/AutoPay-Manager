package com.autopaymanager;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import com.autopaymanager.entity.User;
import com.autopaymanager.service.AutopayService;
import com.autopaymanager.service.ReminderService;
import com.autopaymanager.service.UserService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// @SpringBootTest loads the full Spring application context for integration testing.
// @ActiveProfiles("test") activates application-test.properties so tests use autopay_manager_test.
@SpringBootTest
@ActiveProfiles("test")
public class AutopayManagementStep6CTest {

    @Autowired
    private UserService userService;

    @Autowired
    private AutopayService autopayService;

    @Autowired
    private ReminderService reminderService;

    @Test
    public void testStep6CAutopayLifecycleAndOwnership() {
        // 1. Create two test users
        String email1 = "step6c_owner_" + System.currentTimeMillis() + "@test.com";
        String email2 = "step6c_stranger_" + System.currentTimeMillis() + "@test.com";

        User u1 = new User();
        u1.setFullName("Step 6C Owner");
        u1.setEmail(email1);
        User owner = userService.registerUser(u1, "Password@123");

        User u2 = new User();
        u2.setFullName("Step 6C Stranger");
        u2.setEmail(email2);
        User stranger = userService.registerUser(u2, "Password@123");

        Long ownerId = owner.getId();
        Long strangerId = stranger.getId();

        // 2. Create Autopay for Owner
        Autopay newAutopay = new Autopay();
        newAutopay.setMerchantName("Netflix Premium");
        newAutopay.setAmount(new BigDecimal("19.99"));
        newAutopay.setBillingCycle(BillingCycle.MONTHLY);
        newAutopay.setNextPaymentDate(LocalDate.now().plusDays(10));
        newAutopay.setPaymentMethod("Credit Card");

        Autopay created = autopayService.addAutopay(ownerId, newAutopay);
        Assertions.assertNotNull(created.getId());
        Assertions.assertEquals(AutopayStatus.ACTIVE, created.getStatus());

        // Verify reminder created for ACTIVE autopay
        List<Reminder> reminders = reminderService.getRemindersByAutopayId(created.getId());
        Assertions.assertFalse(reminders.isEmpty(), "Active autopay should have at least one reminder generated");
        Assertions.assertTrue(reminders.stream().anyMatch(r -> r.getReminderStatus() == ReminderStatus.PENDING));

        // 3. Edit Autopay (Update merchant, amount, cycle, next date, method)
        Autopay updateDetails = new Autopay();
        updateDetails.setMerchantName("Netflix 4K Ultra");
        updateDetails.setAmount(new BigDecimal("22.99"));
        updateDetails.setBillingCycle(BillingCycle.MONTHLY);
        updateDetails.setNextPaymentDate(LocalDate.now().plusDays(15));
        updateDetails.setPaymentMethod("Debit Card");

        // Stranger should NOT be able to edit owner's autopay
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            autopayService.updateAutopay(created.getId(), strangerId, updateDetails);
        }, "Unauthorized user should not be able to edit another user's autopay");

        // Owner edits successfully
        Autopay updated = autopayService.updateAutopay(created.getId(), ownerId, updateDetails);
        Assertions.assertEquals("Netflix 4K Ultra", updated.getMerchantName());
        Assertions.assertEquals(new BigDecimal("22.99"), updated.getAmount());
        Assertions.assertEquals("Debit Card", updated.getPaymentMethod());

        // 4. Pause Autopay (ACTIVE -> PAUSED)
        // Stranger cannot pause
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            autopayService.pauseAutopay(created.getId(), strangerId);
        });

        Autopay paused = autopayService.pauseAutopay(created.getId(), ownerId);
        Assertions.assertEquals(AutopayStatus.PAUSED, paused.getStatus());

        // Verify pending reminders are cancelled on pause
        List<Reminder> remindersAfterPause = reminderService.getRemindersByAutopayId(created.getId());
        boolean hasPendingAfterPause = remindersAfterPause.stream().anyMatch(r -> r.getReminderStatus() == ReminderStatus.PENDING);
        Assertions.assertFalse(hasPendingAfterPause, "Paused autopay must have no pending reminders");

        // Pausing an already PAUSED autopay should throw exception
        Assertions.assertThrows(IllegalStateException.class, () -> {
            autopayService.pauseAutopay(created.getId(), ownerId);
        });

        // 5. Resume Autopay (PAUSED -> ACTIVE)
        // Stranger cannot resume
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            autopayService.resumeAutopay(created.getId(), strangerId);
        });

        Autopay resumed = autopayService.resumeAutopay(created.getId(), ownerId);
        Assertions.assertEquals(AutopayStatus.ACTIVE, resumed.getStatus());

        // Verify reminder generated on resume
        List<Reminder> remindersAfterResume = reminderService.getRemindersByAutopayId(created.getId());
        boolean hasPendingAfterResume = remindersAfterResume.stream().anyMatch(r -> r.getReminderStatus() == ReminderStatus.PENDING);
        Assertions.assertTrue(hasPendingAfterResume, "Resumed autopay should generate fresh pending reminders");

        // Resuming an already ACTIVE autopay should throw exception
        Assertions.assertThrows(IllegalStateException.class, () -> {
            autopayService.resumeAutopay(created.getId(), ownerId);
        });

        // 6. Cancel Autopay (ACTIVE -> CANCELLED)
        // Stranger cannot cancel
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            autopayService.cancelAutopay(created.getId(), strangerId);
        });

        Autopay cancelled = autopayService.cancelAutopay(created.getId(), ownerId);
        Assertions.assertEquals(AutopayStatus.CANCELLED, cancelled.getStatus());

        // Verify pending reminders cancelled on cancellation
        List<Reminder> remindersAfterCancel = reminderService.getRemindersByAutopayId(created.getId());
        boolean hasPendingAfterCancel = remindersAfterCancel.stream().anyMatch(r -> r.getReminderStatus() == ReminderStatus.PENDING);
        Assertions.assertFalse(hasPendingAfterCancel, "Cancelled autopay must have no pending reminders");

        // 7. Verify CANCELLED is permanent state: cannot be resumed, paused, or reactivated
        Assertions.assertThrows(IllegalStateException.class, () -> {
            autopayService.resumeAutopay(created.getId(), ownerId);
        }, "Cancelled autopay cannot be resumed");

        Assertions.assertThrows(IllegalStateException.class, () -> {
            autopayService.pauseAutopay(created.getId(), ownerId);
        }, "Cancelled autopay cannot be paused");

        // Attempting to reactivate via updateAutopay should be blocked
        Autopay reactivationAttempt = new Autopay();
        reactivationAttempt.setStatus(AutopayStatus.ACTIVE);
        reactivationAttempt.setMerchantName("Hacked Netflix");
        Assertions.assertThrows(IllegalStateException.class, () -> {
            autopayService.updateAutopay(created.getId(), ownerId, reactivationAttempt);
        }, "Cancelled autopay cannot be reactivated via updateAutopay");
    }
}
