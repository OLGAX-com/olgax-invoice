package com.logicore.olgax.billing.dto;

import java.math.BigDecimal;

/** Carries LineItemResponse billing data. */
public record LineItemResponse(
        Long id,
        Long pricingItemId,
        String description,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal) {
}
