
package com.olgax.invoice.payment.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class PaymentMatchingRequest {

    @NotNull
    @Positive
    private Long invoiceId;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal invoiceAmount;
}
