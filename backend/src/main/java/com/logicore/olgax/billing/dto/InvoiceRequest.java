package com.logicore.olgax.billing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** Carries InvoiceRequest billing data. */
public record InvoiceRequest(
        @NotNull @Positive Long clientId,
        LocalDate issueDate,
        @NotNull LocalDate dueDate,
        Long discountId,
        Long taxId,
        boolean applyEarlyPaymentDiscount,
        @Size(max = 5000) String notes,
        @NotNull @Size(min = 1, max = 100) List<@Valid LineItemRequest> items,
        boolean overrideDuplicate) {
}
