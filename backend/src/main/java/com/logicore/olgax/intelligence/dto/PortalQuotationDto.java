package com.logicore.olgax.intelligence.dto;

import com.logicore.olgax.billing.entity.Quotation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PortalQuotationDto(
        Long id,
        String quotationNumber,
        LocalDate issueDate,
        LocalDate validUntil,
        Quotation.QuotationStatus status,
        BigDecimal grandTotal,
        String currency,
        LocalDateTime acceptedAt,
        String acceptanceEvidence) {
}
