package com.logicore.olgax.billing.dto;

import com.logicore.olgax.billing.entity.Invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Carries InvoiceResponse billing data. */
public record InvoiceResponse(
        Long id,
        String invoiceNumber,
        Long clientId,
        String clientName,
        LocalDate issueDate,
        LocalDate dueDate,
        Invoice.InvoiceStatus status,
        BigDecimal subtotal,
        String discountLabel,
        BigDecimal discountTotal,
        String taxLabel,
        BigDecimal taxRate,
        BigDecimal taxTotal,
        BigDecimal grandTotal,
        BigDecimal amountPaid,
        BigDecimal amountDue,
        String notes,
        List<LineItemResponse> items,
        boolean duplicateWarning,
        String matchingInvoiceNumber,
        boolean overdue,
        String currency,
        boolean published,
        Long selectedDiscountId,
        Long selectedTaxId,
        String deliveryStatus) {
}
