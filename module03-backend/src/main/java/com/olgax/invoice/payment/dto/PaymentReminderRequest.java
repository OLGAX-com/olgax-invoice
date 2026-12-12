package com.olgax.invoice.payment.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentReminderRequest {

    @NotNull
    @Positive
    private Long organizationId;

    @NotNull
    @Positive
    private Long invoiceId;

    @NotNull
    @Positive
    private Long clientId;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal outstandingAmount;

    @NotNull
    @Future
    private LocalDateTime scheduledAt;
}