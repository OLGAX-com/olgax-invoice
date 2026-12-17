package com.olgax.invoice.payment.entity;

public enum GatewayPaymentStatus {
    PENDING,
    SUCCESS,
    FAILED,
    CANCELLED,
    CHARGEDBACK
}