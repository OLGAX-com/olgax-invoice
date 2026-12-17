package com.olgax.invoice.payment.dto;

import com.olgax.invoice.payment.entity.BankSlipStatus;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BankSlipResponse {

    private Long id;
    private Long organizationId;
    private Long invoiceId;
    private Long clientId;
    private BigDecimal amount;
    private String reference;
    private LocalDateTime paidAt;
    private String originalFileName;
    private String rawText;
    private BigDecimal ocrConfidence;
    private boolean requiresManualCheck;
    private BankSlipStatus status;
    private Long paymentId;
    private String reviewNote;
    private LocalDateTime uploadedAt;
    private LocalDateTime reviewedAt;
}