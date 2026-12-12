
package com.olgax.invoice.expense.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ExpenseResponse {

    private Long id;
    private Long organizationId;
    private String vendor;
    private BigDecimal amount;
    private String category;
    private LocalDate expenseDate;
    private String description;
    private String receiptUrl;
    private BigDecimal ocrConfidence;
    private boolean requiresManualCheck;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
