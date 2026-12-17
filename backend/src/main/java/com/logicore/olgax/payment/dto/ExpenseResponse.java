package com.logicore.olgax.payment.dto;

import com.logicore.olgax.payment.entity.Expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ExpenseResponse(
        Long id,
        String vendor,
        BigDecimal amount,
        LocalDate expenseDate,
        String category,
        String receiptImageUrl,
        String ocrRawText,
        BigDecimal ocrConfidenceScore,
        boolean requiresManualCheck,
        String notes,
        LocalDateTime createdAt,
        LocalDate paidOn,
        String currency,
        Long branchId,
        Expense.ApprovalStatus approvalStatus,
        Expense.PaymentStatus paymentStatus) {

    public static ExpenseResponse from(Expense expense) {
        return new ExpenseResponse(
                expense.getId(),
                expense.getVendor(),
                expense.getAmount(),
                expense.getExpenseDate(),
                expense.getCategory(),
                expense.getReceiptImageUrl(),
                expense.getOcrRawText(),
                expense.getOcrConfidenceScore(),
                expense.isRequiresManualCheck(),
                expense.getNotes(),
                expense.getCreatedAt(),
                expense.getPaidOn(),
                expense.getCurrency(),
                expense.getBranchId(),
                expense.getApprovalStatus(),
                expense.getPaymentStatus());
    }
}
