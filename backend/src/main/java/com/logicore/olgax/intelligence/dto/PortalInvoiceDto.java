package com.logicore.olgax.intelligence.dto;

import com.logicore.olgax.billing.entity.Invoice;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PortalInvoiceDto(
        Long id,
        String invoiceNumber,
        LocalDate issueDate,
        LocalDate dueDate,
        Invoice.InvoiceStatus status,
        BigDecimal grandTotal,
        BigDecimal amountPaid,
        BigDecimal amountDue,
        String currency) {
}
