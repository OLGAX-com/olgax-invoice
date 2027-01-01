package com.logicore.olgax.intelligence.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DashboardSummaryResponse(
        BigDecimal totalRevenue,
        BigDecimal outstandingBalance,
        long overdueInvoiceCount,
        BigDecimal overdueAmount,
        BigDecimal monthlyExpenses,
        BigDecimal netProfit,
        BigDecimal projected90DayGrowth,
        List<MonthlyTrend> monthlyTrends,
        List<RecentInvoice> recentInvoices,
        List<String> aiInsights) {

    public record MonthlyTrend(String month, BigDecimal revenue, BigDecimal expense) { }

    public record RecentInvoice(
            Long id,
            String invoiceNumber,
            String clientName,
            LocalDate issueDate,
            LocalDate dueDate,
            String status,
            BigDecimal amountDue) { }
}