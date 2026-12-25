package com.autopaymanager.dto.response;

import java.math.BigDecimal;
import java.util.List;

public class DashboardAnalyticsResponse {

    private int totalSubscriptions;
    private int activeSubscriptions;
    private int pausedSubscriptions;
    private int cancelledSubscriptions;
    private int overdueSubscriptionsCount;
    private int activeTrialsCount;
    private int expiringTrialsCount;
    private long pendingRemindersCount;
    private long unreadNotificationsCount;
    private BigDecimal monthlyRecurringTotal;
    private BigDecimal yearlyProjectedTotal;
    private List<AutopayResponse> upcomingPayments;
    private List<AutopayResponse> overduePayments;
    private List<ReminderResponse> upcomingReminders;
    private List<PaymentTransactionResponse> recentTransactions;
    private List<ChartPoint> monthlySpendingTrend;
    private List<CategorySpend> categoryBreakdown;
    private List<StatusSlice> statusDistribution;
    private List<CycleComparison> monthlyVsYearly;

    public static class ChartPoint {
        private String label;
        private BigDecimal amount;
        private long count;

        public ChartPoint(String label, BigDecimal amount, long count) {
            this.label = label;
            this.amount = amount;
            this.count = count;
        }

        public String getLabel() {
            return label;
        }

        public BigDecimal getAmount() {
            return amount;
        }

        public long getCount() {
            return count;
        }
    }

    public static class CategorySpend {
        private String category;
        private int count;
        private BigDecimal monthlyAmount;
        private BigDecimal yearlyAmount;

        public CategorySpend(String category, int count, BigDecimal monthlyAmount, BigDecimal yearlyAmount) {
            this.category = category;
            this.count = count;
            this.monthlyAmount = monthlyAmount;
            this.yearlyAmount = yearlyAmount;
        }

        public String getCategory() {
            return category;
        }

        public int getCount() {
            return count;
        }

        public BigDecimal getMonthlyAmount() {
            return monthlyAmount;
        }

        public BigDecimal getYearlyAmount() {
            return yearlyAmount;
        }
    }

    public static class StatusSlice {
        private String status;
        private int count;

        public StatusSlice(String status, int count) {
            this.status = status;
            this.count = count;
        }

        public String getStatus() {
            return status;
        }

        public int getCount() {
            return count;
        }
    }

    public static class CycleComparison {
        private String cycle;
        private int count;
        private BigDecimal monthlyEquivalent;
        private BigDecimal yearlyProjected;

        public CycleComparison(String cycle, int count, BigDecimal monthlyEquivalent, BigDecimal yearlyProjected) {
            this.cycle = cycle;
            this.count = count;
            this.monthlyEquivalent = monthlyEquivalent;
            this.yearlyProjected = yearlyProjected;
        }

        public String getCycle() {
            return cycle;
        }

        public int getCount() {
            return count;
        }

        public BigDecimal getMonthlyEquivalent() {
            return monthlyEquivalent;
        }

        public BigDecimal getYearlyProjected() {
            return yearlyProjected;
        }
    }

    public int getTotalSubscriptions() { return totalSubscriptions; }
    public void setTotalSubscriptions(int totalSubscriptions) { this.totalSubscriptions = totalSubscriptions; }
    public int getActiveSubscriptions() { return activeSubscriptions; }
    public void setActiveSubscriptions(int activeSubscriptions) { this.activeSubscriptions = activeSubscriptions; }
    public int getPausedSubscriptions() { return pausedSubscriptions; }
    public void setPausedSubscriptions(int pausedSubscriptions) { this.pausedSubscriptions = pausedSubscriptions; }
    public int getCancelledSubscriptions() { return cancelledSubscriptions; }
    public void setCancelledSubscriptions(int cancelledSubscriptions) { this.cancelledSubscriptions = cancelledSubscriptions; }
    public int getOverdueSubscriptionsCount() { return overdueSubscriptionsCount; }
    public void setOverdueSubscriptionsCount(int overdueSubscriptionsCount) { this.overdueSubscriptionsCount = overdueSubscriptionsCount; }
    public int getActiveTrialsCount() { return activeTrialsCount; }
    public void setActiveTrialsCount(int activeTrialsCount) { this.activeTrialsCount = activeTrialsCount; }
    public int getExpiringTrialsCount() { return expiringTrialsCount; }
    public void setExpiringTrialsCount(int expiringTrialsCount) { this.expiringTrialsCount = expiringTrialsCount; }
    public long getPendingRemindersCount() { return pendingRemindersCount; }
    public void setPendingRemindersCount(long pendingRemindersCount) { this.pendingRemindersCount = pendingRemindersCount; }
    public long getUnreadNotificationsCount() { return unreadNotificationsCount; }
    public void setUnreadNotificationsCount(long unreadNotificationsCount) { this.unreadNotificationsCount = unreadNotificationsCount; }
    public BigDecimal getMonthlyRecurringTotal() { return monthlyRecurringTotal; }
    public void setMonthlyRecurringTotal(BigDecimal monthlyRecurringTotal) { this.monthlyRecurringTotal = monthlyRecurringTotal; }
    public BigDecimal getYearlyProjectedTotal() { return yearlyProjectedTotal; }
    public void setYearlyProjectedTotal(BigDecimal yearlyProjectedTotal) { this.yearlyProjectedTotal = yearlyProjectedTotal; }
    public List<AutopayResponse> getUpcomingPayments() { return upcomingPayments; }
    public void setUpcomingPayments(List<AutopayResponse> upcomingPayments) { this.upcomingPayments = upcomingPayments; }
    public List<AutopayResponse> getOverduePayments() { return overduePayments; }
    public void setOverduePayments(List<AutopayResponse> overduePayments) { this.overduePayments = overduePayments; }
    public List<ReminderResponse> getUpcomingReminders() { return upcomingReminders; }
    public void setUpcomingReminders(List<ReminderResponse> upcomingReminders) { this.upcomingReminders = upcomingReminders; }
    public List<PaymentTransactionResponse> getRecentTransactions() { return recentTransactions; }
    public void setRecentTransactions(List<PaymentTransactionResponse> recentTransactions) { this.recentTransactions = recentTransactions; }
    public List<ChartPoint> getMonthlySpendingTrend() { return monthlySpendingTrend; }
    public void setMonthlySpendingTrend(List<ChartPoint> monthlySpendingTrend) { this.monthlySpendingTrend = monthlySpendingTrend; }
    public List<CategorySpend> getCategoryBreakdown() { return categoryBreakdown; }
    public void setCategoryBreakdown(List<CategorySpend> categoryBreakdown) { this.categoryBreakdown = categoryBreakdown; }
    public List<StatusSlice> getStatusDistribution() { return statusDistribution; }
    public void setStatusDistribution(List<StatusSlice> statusDistribution) { this.statusDistribution = statusDistribution; }
    public List<CycleComparison> getMonthlyVsYearly() { return monthlyVsYearly; }
    public void setMonthlyVsYearly(List<CycleComparison> monthlyVsYearly) { this.monthlyVsYearly = monthlyVsYearly; }
}
