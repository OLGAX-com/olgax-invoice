package com.logicore.olgax.payment.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseRequest(
        @NotBlank @Size(max = 200) String vendor,
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 4) BigDecimal amount,
        @NotNull @PastOrPresent LocalDate expenseDate,
        @NotBlank @Size(max = 100) String category,
        @Size(max = 1000) String receiptImageUrl,
        @Size(max = 10000) String ocrRawText,
        @DecimalMin("0.0") @DecimalMax("1.0") @Digits(integer = 1, fraction = 4) BigDecimal ocrConfidenceScore,
        boolean requiresManualCheck,
        boolean reviewed,
        @Size(max = 10000) String notes,
        Boolean paid,
        @PastOrPresent LocalDate paidOn,
        Long branchId,
        String approvalStatus) {
}
