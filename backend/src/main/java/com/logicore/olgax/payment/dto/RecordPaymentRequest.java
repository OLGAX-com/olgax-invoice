package com.logicore.olgax.payment.dto;

import com.logicore.olgax.payment.entity.Payment;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecordPaymentRequest(
        @NotNull @Positive Long invoiceId,
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 4) BigDecimal amount,
        @NotNull Payment.PaymentMethod paymentMethod,
        @Size(max = 255) String gatewayReference,
        @Size(max = 10000) String notes,
        LocalDate paymentDate,
        @Size(max = 80) String requestKey) {
    public RecordPaymentRequest(Long invoiceId, BigDecimal amount, Payment.PaymentMethod paymentMethod,
                                String gatewayReference, String notes) {
        this(invoiceId, amount, paymentMethod, gatewayReference, notes, null, null);
    }
}
