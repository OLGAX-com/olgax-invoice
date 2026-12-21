
package com.logicore.olgax.payment.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BankSlipReviewRequest(

        @NotNull
        Boolean approved,

        @DecimalMin("0.01")
        @Digits(integer = 15, fraction = 4)
        BigDecimal amount,

        @Size(max = 255)
        String paymentReference,

        @PastOrPresent
        LocalDate paymentDate,

        @Size(max = 1000)
        String reviewNote

) {
}
