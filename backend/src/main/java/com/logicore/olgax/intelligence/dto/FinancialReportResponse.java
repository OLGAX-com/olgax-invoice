package com.logicore.olgax.intelligence.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record FinancialReportResponse(
        ReportType reportType,
        LocalDateTime generatedAt,
        List<Map<String, Object>> rows,
        Map<String, BigDecimal> totals) {
    public enum ReportType {
        INCOME_STATEMENT,
        TAX_SUMMARY,
        AGING_REPORT
    }
}
