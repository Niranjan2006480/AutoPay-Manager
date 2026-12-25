package com.autopaymanager;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.service.BillingCalculationService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class BillingCalculationServiceTest {

    private final BillingCalculationService service = new BillingCalculationService();

    @Test
    public void testMonthEndAndLeapYearClamping() {
        // Non-leap year: Jan 31 -> Feb 28
        Assertions.assertEquals(
                LocalDate.of(2025, 2, 28),
                service.calculateNextBillingDate(LocalDate.of(2025, 1, 31), BillingCycle.MONTHLY, null)
        );
        // Leap year: Jan 31 -> Feb 29
        Assertions.assertEquals(
                LocalDate.of(2024, 2, 29),
                service.calculateNextBillingDate(LocalDate.of(2024, 1, 31), BillingCycle.MONTHLY, null)
        );
        // Leap day yearly -> Feb 28 in next non-leap year
        Assertions.assertEquals(
                LocalDate.of(2025, 2, 28),
                service.calculateNextBillingDate(LocalDate.of(2024, 2, 29), BillingCycle.YEARLY, null)
        );
        // Anchor preservation: Jan 31 + 2 months = Mar 31
        Assertions.assertEquals(
                LocalDate.of(2025, 3, 31),
                service.advanceFromAnchor(LocalDate.of(2025, 1, 31), 2, BillingCycle.MONTHLY, null)
        );
    }

    @Test
    public void testAllBillingFrequencies() {
        LocalDate base = LocalDate.of(2026, 1, 15);
        Assertions.assertEquals(LocalDate.of(2026, 1, 22), service.calculateNextBillingDate(base, BillingCycle.WEEKLY, null));
        Assertions.assertEquals(LocalDate.of(2026, 2, 15), service.calculateNextBillingDate(base, BillingCycle.MONTHLY, null));
        Assertions.assertEquals(LocalDate.of(2026, 4, 15), service.calculateNextBillingDate(base, BillingCycle.QUARTERLY, null));
        Assertions.assertEquals(LocalDate.of(2026, 7, 15), service.calculateNextBillingDate(base, BillingCycle.HALF_YEARLY, null));
        Assertions.assertEquals(LocalDate.of(2027, 1, 15), service.calculateNextBillingDate(base, BillingCycle.YEARLY, null));
        Assertions.assertEquals(LocalDate.of(2026, 2, 24), service.calculateNextBillingDate(base, BillingCycle.CUSTOM, 40));
    }

    @Test
    public void testSkippedCyclesAndPausedBehavior() {
        Autopay active = new Autopay();
        active.setStatus(AutopayStatus.ACTIVE);
        active.setBillingCycle(BillingCycle.MONTHLY);
        active.setStartDate(LocalDate.of(2026, 1, 31));
        active.setNextPaymentDate(LocalDate.of(2026, 1, 31));

        LocalDate caughtUp = service.calculateNextUpcomingDate(active, LocalDate.of(2026, 4, 10));
        Assertions.assertEquals(LocalDate.of(2026, 4, 30), caughtUp);

        Autopay paused = new Autopay();
        paused.setStatus(AutopayStatus.PAUSED);
        paused.setBillingCycle(BillingCycle.MONTHLY);
        paused.setNextPaymentDate(LocalDate.of(2026, 1, 31));
        Assertions.assertEquals(LocalDate.of(2026, 1, 31),
                service.calculateNextUpcomingDate(paused, LocalDate.of(2026, 4, 10)));
        Assertions.assertThrows(IllegalStateException.class,
                () -> service.advanceOneCycle(paused, false, LocalDate.of(2026, 4, 10)));
    }

    @Test
    public void testMonthlyAndYearlyTotals() {
        Autopay monthly = new Autopay();
        monthly.setStatus(AutopayStatus.ACTIVE);
        monthly.setAmount(new BigDecimal("100.00"));
        monthly.setBillingCycle(BillingCycle.MONTHLY);

        Autopay halfYearly = new Autopay();
        halfYearly.setStatus(AutopayStatus.ACTIVE);
        halfYearly.setAmount(new BigDecimal("600.00"));
        halfYearly.setBillingCycle(BillingCycle.HALF_YEARLY);

        Autopay yearly = new Autopay();
        yearly.setStatus(AutopayStatus.ACTIVE);
        yearly.setAmount(new BigDecimal("1200.00"));
        yearly.setBillingCycle(BillingCycle.YEARLY);

        Autopay paused = new Autopay();
        paused.setStatus(AutopayStatus.PAUSED);
        paused.setAmount(new BigDecimal("9999.00"));
        paused.setBillingCycle(BillingCycle.MONTHLY);

        List<Autopay> list = List.of(monthly, halfYearly, yearly, paused);
        Assertions.assertEquals(new BigDecimal("300.00"), service.calculateTotalMonthlyRecurring(list));
        Assertions.assertEquals(new BigDecimal("3600.00"), service.calculateTotalYearlyProjected(list));
    }

    @Test
    public void testTrialExpiryCalculation() {
        LocalDate start = LocalDate.of(2026, 3, 1);
        Assertions.assertEquals(LocalDate.of(2026, 3, 15), service.calculateTrialExpiryDate(start, null, 14));
        Assertions.assertEquals(LocalDate.of(2026, 3, 31), service.calculateTrialExpiryDate(start, LocalDate.of(2026, 3, 31), null));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.calculateTrialExpiryDate(start, LocalDate.of(2026, 2, 20), null));
    }
}
