package com.autopaymanager.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * Response DTO representing dashboard summary metrics for GET /api/autopays/summary.
 * Reuses the same metrics displayed by the existing DashboardView.
 */
public class AutopaySummaryResponse {

    private int activeAutopaysCount;
    private int totalAutopaysCount;
    private BigDecimal monthlyRecurringTotal;
    private int upcomingPaymentsCount;
    private long pendingRemindersCount;
    private List<AutopayResponse> upcomingPayments;
    private List<ReminderResponse> recentReminders;

    public AutopaySummaryResponse() {
    }

    public int getActiveAutopaysCount() {
        return activeAutopaysCount;
    }

    public void setActiveAutopaysCount(int activeAutopaysCount) {
        this.activeAutopaysCount = activeAutopaysCount;
    }

    public int getTotalAutopaysCount() {
        return totalAutopaysCount;
    }

    public void setTotalAutopaysCount(int totalAutopaysCount) {
        this.totalAutopaysCount = totalAutopaysCount;
    }

    public BigDecimal getMonthlyRecurringTotal() {
        return monthlyRecurringTotal;
    }

    public void setMonthlyRecurringTotal(BigDecimal monthlyRecurringTotal) {
        this.monthlyRecurringTotal = monthlyRecurringTotal;
    }

    public int getUpcomingPaymentsCount() {
        return upcomingPaymentsCount;
    }

    public void setUpcomingPaymentsCount(int upcomingPaymentsCount) {
        this.upcomingPaymentsCount = upcomingPaymentsCount;
    }

    public long getPendingRemindersCount() {
        return pendingRemindersCount;
    }

    public void setPendingRemindersCount(long pendingRemindersCount) {
        this.pendingRemindersCount = pendingRemindersCount;
    }

    public List<AutopayResponse> getUpcomingPayments() {
        return upcomingPayments;
    }

    public void setUpcomingPayments(List<AutopayResponse> upcomingPayments) {
        this.upcomingPayments = upcomingPayments;
    }

    public List<ReminderResponse> getRecentReminders() {
        return recentReminders;
    }

    public void setRecentReminders(List<ReminderResponse> recentReminders) {
        this.recentReminders = recentReminders;
    }
}
