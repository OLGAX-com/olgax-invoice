package com.logicore.olgax.billing.dto;

import com.logicore.olgax.billing.entity.Discount;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Carries DiscountDto billing data. */
public record DiscountDto(
        Long id,
        @NotBlank @Size(max = 150) String name,
        @NotNull Discount.DiscountType type,
        @NotNull @DecimalMin("0.00") BigDecimal value,
        @DecimalMin("0.00") BigDecimal minAmount,
        Integer minQuantity,
        LocalDate validFrom,
        LocalDate validTo,
        Boolean active) {

    public static DiscountDto from(Discount discount) {
        return new DiscountDto(
                discount.getId(), discount.getName(), discount.getType(), discount.getValue(),
                discount.getMinAmount(), discount.getMinQuantity(), discount.getValidFrom(),
                discount.getValidTo(), discount.isActive());
    }
}
