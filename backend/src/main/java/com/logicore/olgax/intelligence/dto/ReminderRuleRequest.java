package com.logicore.olgax.intelligence.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ReminderRuleRequest(
        @NotNull @Min(0) @Max(90) Integer daysBeforeDue,
        @NotNull @Min(1) @Max(365) Integer firstOverdueAfterDays,
        @NotNull @Min(1) @Max(90) Integer repeatEveryDays,
        @NotNull @DecimalMin("0.00") @Digits(integer = 15, fraction = 4) BigDecimal minimumBalance,
        boolean enabled) {
}
