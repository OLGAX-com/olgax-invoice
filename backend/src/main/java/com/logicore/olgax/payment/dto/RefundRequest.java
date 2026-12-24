package com.logicore.olgax.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RefundRequest(
        @NotBlank @Size(max = 500) String reason,
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 4) BigDecimal refundAmount,
        @Size(max = 80) String requestKey) {
    public RefundRequest(String reason, BigDecimal refundAmount) {
        this(reason, refundAmount, null);
    }
}
