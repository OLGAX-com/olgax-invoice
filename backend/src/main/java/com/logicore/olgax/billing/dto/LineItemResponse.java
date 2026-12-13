package com.logicore.olgax.billing.dto;

import java.math.BigDecimal;

public record LineItemResponse(
        Long id,
        Long pricingItemId,
        String description,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal) {
}
