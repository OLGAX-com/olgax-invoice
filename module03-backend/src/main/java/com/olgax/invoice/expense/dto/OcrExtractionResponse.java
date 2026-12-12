
package com.olgax.invoice.expense.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OcrExtractionResponse {

    private String vendor;
    private BigDecimal amount;
    private LocalDate expenseDate;
    private String suggestedCategory;
    private String rawText;
    private BigDecimal confidence;
    private boolean requiresManualCheck;
}
