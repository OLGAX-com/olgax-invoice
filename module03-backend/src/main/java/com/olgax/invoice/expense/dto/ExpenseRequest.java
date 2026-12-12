
package com.olgax.invoice.expense.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class ExpenseRequest {

    @NotNull
    @Positive
    private Long organizationId;

    @NotBlank
    @Size(max = 255)
    private String vendor;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal amount;

    @NotBlank
    @Size(max = 100)
    private String category;

    @NotNull
    @PastOrPresent
    private LocalDate expenseDate;

    @Size(max = 1000)
    private String description;
}
