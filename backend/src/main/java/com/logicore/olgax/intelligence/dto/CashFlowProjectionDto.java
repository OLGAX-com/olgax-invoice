package com.logicore.olgax.intelligence.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CashFlowProjectionDto(
        LocalDate targetDate,
        BigDecimal projectedInflow,
        BigDecimal projectedOutflow,
        BigDecimal confidenceLower,
        BigDecimal confidenceUpper) {
}
