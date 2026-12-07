package com.logicore.olgax.intelligence.dto;

import com.logicore.olgax.billing.entity.Invoice;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AssistantInvoiceReferenceDto(
        Long id,
        String invoiceNumber,
        Invoice.InvoiceStatus status,
        LocalDate dueDate,
        BigDecimal amountDue) {
}
