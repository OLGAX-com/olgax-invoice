package com.logicore.olgax.billing.dto;

import com.logicore.olgax.billing.entity.Quotation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Carries QuotationResponse billing data. */
public record QuotationResponse(
        Long id,
        String quotationNumber,
        Long clientId,
        String clientName,
        LocalDate issueDate,
        LocalDate validUntil,
        Quotation.QuotationStatus status,
        BigDecimal subtotal,
        String discountLabel,
        BigDecimal discountTotal,
        String taxLabel,
        BigDecimal taxRate,
        BigDecimal taxTotal,
        BigDecimal grandTotal,
        String notes,
        List<LineItemResponse> items,
        Long selectedDiscountId,
        Long selectedTaxId,
        boolean expired,
        LocalDateTime acceptedAt,
        String acceptanceEvidence,
        String currency) {
}
