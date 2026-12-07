package com.logicore.olgax.payment.dto;

import com.logicore.olgax.payment.entity.Payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        Long invoiceId,
        String invoiceNumber,
        Long originalPaymentId,
        BigDecimal amount,
        LocalDateTime paymentDate,
        Payment.PaymentMethod paymentMethod,
        String gatewayReference,
        Payment.PaymentStatus status,
        boolean isAnomaly,
        String anomalyReason,
        String refundReason,
        String notes) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getInvoice() == null ? null : payment.getInvoice().getId(),
                payment.getInvoice() == null ? null : payment.getInvoice().getInvoiceNumber(),
                payment.getOriginalPayment() == null ? null : payment.getOriginalPayment().getId(),
                payment.getAmount(),
                payment.getPaymentDate(),
                payment.getPaymentMethod(),
                payment.getGatewayReferenceEvidence() == null
                        ? payment.getGatewayReference() : payment.getGatewayReferenceEvidence(),
                payment.getStatus(),
                payment.isAnomaly(),
                payment.getAnomalyReason(),
                payment.getRefundReason(),
                payment.getNotes());
    }
}
