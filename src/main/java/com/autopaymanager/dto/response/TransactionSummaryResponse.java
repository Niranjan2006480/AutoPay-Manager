package com.autopaymanager.dto.response;

import java.math.BigDecimal;
import java.util.List;

public class TransactionSummaryResponse {

    private int totalCount;
    private long successfulCount;
    private long failedCount;
    private long pendingCount;
    private long refundedCount;
    private BigDecimal successfulTotal;
    private BigDecimal refundedTotal;
    private List<MonthlyTotalItem> monthlyBreakdown;

    public static class MonthlyTotalItem {
        private String month;
        private BigDecimal total;
        private long count;

        public MonthlyTotalItem() {
        }

        public MonthlyTotalItem(String month, BigDecimal total, long count) {
            this.month = month;
            this.total = total;
            this.count = count;
        }

        public String getMonth() {
            return month;
        }

        public void setMonth(String month) {
            this.month = month;
        }

        public BigDecimal getTotal() {
            return total;
        }

        public void setTotal(BigDecimal total) {
            this.total = total;
        }

        public long getCount() {
            return count;
        }

        public void setCount(long count) {
            this.count = count;
        }
    }

    public int getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(int totalCount) {
        this.totalCount = totalCount;
    }

    public long getSuccessfulCount() {
        return successfulCount;
    }

    public void setSuccessfulCount(long successfulCount) {
        this.successfulCount = successfulCount;
    }

    public long getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(long failedCount) {
        this.failedCount = failedCount;
    }

    public long getPendingCount() {
        return pendingCount;
    }

    public void setPendingCount(long pendingCount) {
        this.pendingCount = pendingCount;
    }

    public long getRefundedCount() {
        return refundedCount;
    }

    public void setRefundedCount(long refundedCount) {
        this.refundedCount = refundedCount;
    }

    public BigDecimal getSuccessfulTotal() {
        return successfulTotal;
    }

    public void setSuccessfulTotal(BigDecimal successfulTotal) {
        this.successfulTotal = successfulTotal;
    }

    public BigDecimal getRefundedTotal() {
        return refundedTotal;
    }

    public void setRefundedTotal(BigDecimal refundedTotal) {
        this.refundedTotal = refundedTotal;
    }

    public List<MonthlyTotalItem> getMonthlyBreakdown() {
        return monthlyBreakdown;
    }

    public void setMonthlyBreakdown(List<MonthlyTotalItem> monthlyBreakdown) {
        this.monthlyBreakdown = monthlyBreakdown;
    }
}
