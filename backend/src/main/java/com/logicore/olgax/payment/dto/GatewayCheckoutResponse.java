package com.logicore.olgax.payment.dto;

import java.math.BigDecimal;

public record GatewayCheckoutResponse(
        String checkoutUrl,
        String gatewayReference,
        GatewayCheckoutRequest.Provider provider,
        BigDecimal amount,
        Long organizationId) {
}
