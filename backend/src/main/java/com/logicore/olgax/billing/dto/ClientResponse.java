package com.logicore.olgax.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Carries ClientResponse billing data. */
public record ClientResponse(
        Long id,
        String name,
        String email,
        String phone,
        String address,
        String taxNo,
        int latePaymentCount,
        BigDecimal totalBilled,
        BigDecimal outstandingBalance,
        boolean portalAccountEnabled,
        boolean portalLinked,
        boolean portalInvitationPending,
        boolean archived,
        LocalDateTime createdAt) {
}
