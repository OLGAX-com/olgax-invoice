package com.logicore.olgax.payment.dto;

import java.math.BigDecimal;

public record PayHereCheckoutResponse(
        String orderId,
        String merchantId,
        String checkoutUrl,
        String returnUrl,
        String cancelUrl,
        String notifyUrl,
        String items,
        BigDecimal amount,
        String currency,
        String hash,
        String firstName,
        String lastName,
        String email,
        String phone,
        String address
) {
}