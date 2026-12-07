package com.logicore.olgax.intelligence.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CashFlowForecastResponse(
        LocalDateTime forecastRunDate,
        List<CashFlowProjectionDto> projections,
        List<String> anomalies,
        BigDecimal projectedNetCashFlow) {
}
