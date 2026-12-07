package com.logicore.olgax.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record WebhookPayload(
        @NotNull GatewayCheckoutRequest.Provider provider,
        @NotNull @Positive Long organizationId,
        @NotBlank @Size(max = 255) String gatewayReference,
        @NotNull EventStatus status,
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 4) BigDecimal amount,
        @NotBlank @Size(max = 128) String signature) {
    public enum EventStatus {
        SUCCEEDED,
        FAILED
    }
}
