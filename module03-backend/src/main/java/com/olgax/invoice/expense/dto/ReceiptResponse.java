package com.olgax.invoice.expense.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReceiptResponse {

    private Long id;
    private Long organizationId;
    private String originalFileName;
    private String rawText;
    private BigDecimal confidence;
    private boolean requiresManualCheck;
    private boolean reviewed;
    private Long expenseId;
    private LocalDateTime uploadedAt;
}