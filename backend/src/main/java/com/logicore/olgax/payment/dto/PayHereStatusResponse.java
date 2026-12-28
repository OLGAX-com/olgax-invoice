package com.logicore.olgax.payment.dto;

import java.math.BigDecimal;

public record PayHereStatusResponse(
        String orderId,
        Long invoiceId,
        BigDecimal amount,
        String currency,
        String status,
        Long paymentId
) {
}