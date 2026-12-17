package com.logicore.olgax.intelligence.dto;

import com.logicore.olgax.payment.entity.Payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PortalPaymentDto(
        Long id,
        Long invoiceId,
        String invoiceNumber,
        BigDecimal amount,
        LocalDateTime paymentDate,
        Payment.PaymentMethod paymentMethod,
        Payment.PaymentStatus status,
        String currency) {
}
