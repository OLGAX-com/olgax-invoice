package com.logicore.olgax.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record OcrExtractionResponse(
        String vendor,
        BigDecimal amount,
        LocalDate expenseDate,
        String suggestedCategory,
        BigDecimal confidenceScore,
        boolean requiresManualCheck,
        String receiptImageUrl,
        String rawText) {
}
