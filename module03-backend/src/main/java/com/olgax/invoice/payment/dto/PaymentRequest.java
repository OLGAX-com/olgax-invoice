package com.olgax.invoice.payment.dto;

import com.olgax.invoice.payment.entity.PaymentMethod;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class PaymentRequest {

    @NotNull
    @Positive
    private Long organizationId;

    @Positive
    private Long invoiceId;

    @NotNull
    @Positive
    private Long clientId;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal amount;

    @NotNull
    private PaymentMethod method;

    @NotBlank
    @Size(max = 255)
    private String reference;

    @NotNull
    @PastOrPresent
    private LocalDateTime paidAt;
}