
package com.logicore.olgax.payment.dto;

import com.logicore.olgax.payment.entity.BankSlip;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record BankSlipResponse(
        Long id,
        Long organizationId,
        Long branchId,
        Long invoiceId,
        Long clientId,
        String originalFilename,
        BigDecimal amount,
        String paymentReference,
        LocalDate paymentDate,
        String ocrRawText,
        BigDecimal ocrConfidence,
        boolean requiresManualCheck,
        BankSlip.Status status,
        Long paymentId,
        String reviewNote,
        LocalDateTime uploadedAt,
        LocalDateTime reviewedAt
) {

    public static BankSlipResponse from(BankSlip slip) {
        return new BankSlipResponse(
                slip.getId(),
                slip.getOrganizationId(),
                slip.getBranchId(),
                slip.getInvoiceId(),
                slip.getClientId(),
                slip.getOriginalFilename(),
                slip.getAmount(),
                slip.getPaymentReference(),
                slip.getPaymentDate(),
                slip.getOcrRawText(),
                slip.getOcrConfidence(),
                slip.getStatus() == BankSlip.Status.PENDING,
                slip.getStatus(),
                slip.getPaymentId(),
                slip.getReviewNote(),
                slip.getUploadedAt(),
                slip.getReviewedAt()
        );
    }
}
