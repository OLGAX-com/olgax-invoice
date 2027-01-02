package com.logicore.olgax.billing.dto;

import com.logicore.olgax.billing.entity.PricingItem;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Carries PricingItemDto billing data. */
public record PricingItemDto(
        Long id,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 1000) String description,
        @NotNull @DecimalMin("0.00") BigDecimal basePrice,
        @Size(max = 50) String unit,
        Boolean active) {

    public static PricingItemDto from(PricingItem item) {
        return new PricingItemDto(
                item.getId(), item.getName(), item.getDescription(), item.getBasePrice(), item.getUnit(),
                item.isActive());
    }
}
