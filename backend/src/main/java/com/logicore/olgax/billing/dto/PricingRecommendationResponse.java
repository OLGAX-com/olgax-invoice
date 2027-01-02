package com.logicore.olgax.billing.dto;

import java.math.BigDecimal;
import java.util.List;

/** Carries PricingRecommendationResponse billing data. */
public record PricingRecommendationResponse(
        Long clientId,
        int pastInvoiceCount,
        BigDecimal lifetimeBilled,
        DiscountDto recommendedDiscount,
        BigDecimal recommendedDiscountAmount,
        List<ItemRecommendation> recommendedItems) {

/** Carries ItemRecommendation billing data. */
    public record ItemRecommendation(
            Long pricingItemId,
            String name,
            BigDecimal basePrice,
            BigDecimal recommendedPrice,
            int priorUnits,
            String reason) {
    }
}
