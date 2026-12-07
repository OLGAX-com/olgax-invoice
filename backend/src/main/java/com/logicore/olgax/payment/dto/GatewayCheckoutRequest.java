package com.logicore.olgax.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GatewayCheckoutRequest(
        @NotNull @Positive Long invoiceId,
        @NotNull Provider provider) {
    public enum Provider {
        STRIPE,
        PAYPAL
    }
}
