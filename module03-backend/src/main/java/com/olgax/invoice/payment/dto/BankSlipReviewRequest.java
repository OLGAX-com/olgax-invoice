package com.olgax.invoice.payment.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class BankSlipReviewRequest {

    @NotNull
    private Boolean approved;

    @DecimalMin("0.01")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal amount;

    @Size(max = 255)
    private String reference;

    @PastOrPresent
    private LocalDateTime paidAt;

    @Size(max = 1000)
    private String reviewNote;
}