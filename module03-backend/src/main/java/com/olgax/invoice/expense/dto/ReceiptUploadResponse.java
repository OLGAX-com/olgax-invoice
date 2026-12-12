package com.olgax.invoice.expense.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReceiptUploadResponse {

    private ReceiptResponse receipt;

    private OcrExtractionResponse extractedData;
}