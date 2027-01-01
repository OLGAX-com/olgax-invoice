package com.logicore.olgax.billing.dto;

import com.logicore.olgax.billing.entity.Tax;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Carries TaxDto billing data. */
public record TaxDto(
        Long id,
        @NotBlank @Size(max = 150) String name,
        @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal rate,
        Boolean isDefault) {

    public static TaxDto from(Tax tax) {
        return new TaxDto(tax.getId(), tax.getName(), tax.getRate(), tax.isDefault());
    }
}
