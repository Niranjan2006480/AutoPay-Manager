package com.autopaymanager.service;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Centralized billing calculation engine for AutoPay-Manager.
 * All recurring date advancement, skipped-cycle catch-up, month-end/leap-year clamping,
 * monthly equivalent math, and yearly projections live exclusively in this service.
 */
@Service
public class BillingCalculationService {

    private static final BigDecimal WEEKS_PER_YEAR = BigDecimal.valueOf(52);
    private static final BigDecimal MONTHS_PER_YEAR = BigDecimal.valueOf(12);
    private static final BigDecimal DAYS_PER_YEAR = BigDecimal.valueOf(365);

    /**
     * Advances a billing date by exactly one cycle while safely clamping month-end
     * and leap-year dates (e.g. 2024-01-31 -> 2024-02-29, 2025-01-31 -> 2025-02-28).
     */
    public LocalDate calculateNextBillingDate(LocalDate baseDate, BillingCycle cycle, Integer customIntervalDays) {
        if (baseDate == null) {
            throw new IllegalArgumentException("Base billing date is required");
        }
        if (cycle == null) {
            throw new IllegalArgumentException("Billing cycle is required");
        }
        return advanceFromAnchor(baseDate, 1, cycle, customIntervalDays);
    }

    /**
     * Computes the billing date that is {@code steps} cycles after {@code anchorDate},
     * preserving the original day-of-month where the target month has enough days
     * (e.g. Jan 31 + 1 month = Feb 28, Jan 31 + 2 months = Mar 31).
     */
    public LocalDate advanceFromAnchor(LocalDate anchorDate, int steps, BillingCycle cycle, Integer customIntervalDays) {
        if (anchorDate == null || cycle == null) {
            throw new IllegalArgumentException("Anchor date and billing cycle are required");
        }
        if (steps <= 0) {
            return anchorDate;
        }
        return switch (cycle) {
            case WEEKLY -> anchorDate.plusWeeks(steps);
            case MONTHLY -> addMonthsClamped(anchorDate, steps);
            case QUARTERLY -> addMonthsClamped(anchorDate, (long) steps * 3L);
            case HALF_YEARLY -> addMonthsClamped(anchorDate, (long) steps * 6L);
            case YEARLY -> addYearsClamped(anchorDate, steps);
            case CUSTOM -> {
                int interval = validateCustomInterval(customIntervalDays);
                yield anchorDate.plusDays((long) steps * interval);
            }
        };
    }

    /**
     * Advances an overdue subscription date across any skipped billing cycles until the
     * resulting date is on or after {@code referenceDate}. Does NOT modify paused or cancelled records.
     */
    public LocalDate calculateNextUpcomingDate(Autopay autopay, LocalDate referenceDate) {
        if (autopay == null || autopay.getNextPaymentDate() == null || autopay.getBillingCycle() == null) {
            throw new IllegalArgumentException("Autopay billing schedule is incomplete");
        }
        if (autopay.getStatus() == AutopayStatus.PAUSED || autopay.getStatus() == AutopayStatus.CANCELLED) {
            return autopay.getNextPaymentDate();
        }
        LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();
        LocalDate current = autopay.getNextPaymentDate();
        if (!current.isBefore(ref)) {
            return current;
        }

        LocalDate anchor = autopay.getStartDate() != null ? autopay.getStartDate() : current;
        int safetyCounter = 0;
        int maxSteps = 2000;

        if (!anchor.isAfter(current)) {
            // Walk forward from anchor so month-end day is preserved (e.g. Jan 31 -> Feb 28 -> Mar 31)
            int steps = 1;
            LocalDate candidate = advanceFromAnchor(anchor, steps, autopay.getBillingCycle(), autopay.getCustomIntervalDays());
            while (candidate.isBefore(ref) && safetyCounter < maxSteps) {
                steps++;
                safetyCounter++;
                candidate = advanceFromAnchor(anchor, steps, autopay.getBillingCycle(), autopay.getCustomIntervalDays());
            }
            return candidate;
        }

        while (current.isBefore(ref) && safetyCounter < maxSteps) {
            current = calculateNextBillingDate(current, autopay.getBillingCycle(), autopay.getCustomIntervalDays());
            safetyCounter++;
        }
        return current;
    }

    /**
     * Explicitly advances an ACTIVE subscription by one billing cycle (or skips past cycles if requested).
     * Never invoked automatically when a reminder is sent or a due date merely arrives.
     */
    public LocalDate advanceOneCycle(Autopay autopay, boolean skipPastCycles, LocalDate referenceDate) {
        if (autopay == null) {
            throw new IllegalArgumentException("Autopay cannot be null");
        }
        if (autopay.getStatus() != AutopayStatus.ACTIVE) {
            throw new IllegalStateException("Cannot advance billing cycle for a " + autopay.getStatus() + " subscription");
        }
        LocalDate current = autopay.getNextPaymentDate();
        LocalDate next = calculateNextBillingDate(current, autopay.getBillingCycle(), autopay.getCustomIntervalDays());
        if (skipPastCycles) {
            LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();
            int safety = 0;
            while (next.isBefore(ref) && safety < 2000) {
                next = calculateNextBillingDate(next, autopay.getBillingCycle(), autopay.getCustomIntervalDays());
                safety++;
            }
        }
        return next;
    }

    /**
     * Converts a recurring amount to its normalized monthly equivalent (4-decimal intermediate precision).
     */
    public BigDecimal toMonthlyEquivalentUnrounded(BigDecimal amount, BillingCycle cycle, Integer customIntervalDays) {
        if (amount == null || cycle == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return switch (cycle) {
            case MONTHLY -> amount;
            case WEEKLY -> amount.multiply(WEEKS_PER_YEAR).divide(MONTHS_PER_YEAR, 4, RoundingMode.HALF_UP);
            case QUARTERLY -> amount.divide(BigDecimal.valueOf(3), 4, RoundingMode.HALF_UP);
            case HALF_YEARLY -> amount.divide(BigDecimal.valueOf(6), 4, RoundingMode.HALF_UP);
            case YEARLY -> amount.divide(MONTHS_PER_YEAR, 4, RoundingMode.HALF_UP);
            case CUSTOM -> {
                int interval = (customIntervalDays != null && customIntervalDays > 0) ? customIntervalDays : 30;
                yield amount.multiply(DAYS_PER_YEAR)
                        .divide(BigDecimal.valueOf(interval).multiply(MONTHS_PER_YEAR), 4, RoundingMode.HALF_UP);
            }
        };
    }

    public BigDecimal calculateMonthlyEquivalent(BigDecimal amount, BillingCycle cycle, Integer customIntervalDays) {
        return toMonthlyEquivalentUnrounded(amount, cycle, customIntervalDays).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateYearlyProjected(BigDecimal amount, BillingCycle cycle, Integer customIntervalDays) {
        if (amount == null || cycle == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal yearly = switch (cycle) {
            case WEEKLY -> amount.multiply(WEEKS_PER_YEAR);
            case MONTHLY -> amount.multiply(MONTHS_PER_YEAR);
            case QUARTERLY -> amount.multiply(BigDecimal.valueOf(4));
            case HALF_YEARLY -> amount.multiply(BigDecimal.valueOf(2));
            case YEARLY -> amount;
            case CUSTOM -> {
                int interval = (customIntervalDays != null && customIntervalDays > 0) ? customIntervalDays : 30;
                yield amount.multiply(DAYS_PER_YEAR).divide(BigDecimal.valueOf(interval), 4, RoundingMode.HALF_UP);
            }
        };
        return yearly.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateTotalMonthlyRecurring(List<Autopay> autopays) {
        if (autopays == null || autopays.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Autopay ap : autopays) {
            if (ap.getStatus() == AutopayStatus.ACTIVE) {
                total = total.add(toMonthlyEquivalentUnrounded(ap.getAmount(), ap.getBillingCycle(), ap.getCustomIntervalDays()));
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateTotalYearlyProjected(List<Autopay> autopays) {
        if (autopays == null || autopays.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Autopay ap : autopays) {
            if (ap.getStatus() == AutopayStatus.ACTIVE) {
                total = total.add(calculateYearlyProjected(ap.getAmount(), ap.getBillingCycle(), ap.getCustomIntervalDays()));
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isOverdue(Autopay autopay, LocalDate today) {
        if (autopay == null || autopay.getStatus() != AutopayStatus.ACTIVE || autopay.getNextPaymentDate() == null) {
            return false;
        }
        LocalDate ref = today != null ? today : LocalDate.now();
        return autopay.getNextPaymentDate().isBefore(ref);
    }

    /**
     * Resolves a free trial's expiry date from either an explicit expiry date or startDate + durationDays.
     */
    public LocalDate calculateTrialExpiryDate(LocalDate startDate, LocalDate explicitExpiryDate, Integer durationDays) {
        if (startDate == null) {
            throw new IllegalArgumentException("Trial start date is required");
        }
        if (explicitExpiryDate != null) {
            if (explicitExpiryDate.isBefore(startDate)) {
                throw new IllegalArgumentException("Trial expiry date cannot be before trial start date");
            }
            return explicitExpiryDate;
        }
        if (durationDays == null || durationDays <= 0) {
            throw new IllegalArgumentException("Provide either a trial expiry date or a positive duration in days");
        }
        return startDate.plusDays(durationDays);
    }

    public int validateCustomInterval(Integer customIntervalDays) {
        if (customIntervalDays == null || customIntervalDays < 1 || customIntervalDays > 3650) {
            throw new IllegalArgumentException("Custom billing interval must be between 1 and 3650 days");
        }
        return customIntervalDays;
    }

    private LocalDate addMonthsClamped(LocalDate date, long monthsToAdd) {
        YearMonth targetMonth = YearMonth.from(date).plusMonths(monthsToAdd);
        int clampedDay = Math.min(date.getDayOfMonth(), targetMonth.lengthOfMonth());
        return targetMonth.atDay(clampedDay);
    }

    private LocalDate addYearsClamped(LocalDate date, int yearsToAdd) {
        YearMonth targetMonth = YearMonth.of(date.getYear() + yearsToAdd, date.getMonth());
        int clampedDay = Math.min(date.getDayOfMonth(), targetMonth.lengthOfMonth());
        return targetMonth.atDay(clampedDay);
    }
}
