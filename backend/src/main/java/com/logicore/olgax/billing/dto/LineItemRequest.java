package com.logicore.olgax.billing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Carries LineItemRequest billing data. */
public record LineItemRequest(
        Long pricingItemId,
        @NotBlank @Size(max = 1000) String description,
        @Positive int quantity,
        @NotNull @DecimalMin("0.00") BigDecimal unitPrice) {
}
