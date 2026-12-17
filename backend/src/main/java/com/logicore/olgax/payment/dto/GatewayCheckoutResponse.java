package com.logicore.olgax.payment.dto;

import java.math.BigDecimal;

public record GatewayCheckoutResponse(
        String gatewayReference,
        GatewayCheckoutRequest.Provider provider,
        BigDecimal amount,
        String currency,
        boolean demo) {
}
