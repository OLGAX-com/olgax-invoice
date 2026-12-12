package com.olgax.invoice.expense.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import com.olgax.invoice.expense.dto.*;
import com.olgax.invoice.expense.entity.Receipt;
import com.olgax.invoice.expense.repository.ReceiptRepository;
import com.olgax.invoice.expense.entity.Expense;
import com.olgax.invoice.expense.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReceiptService {

    private final ReceiptRepository receiptRepository;

    private final OcrReceiptService ocrReceiptService;

    private final ReceiptStorageService storageService;
    private final ExpenseRepository expenseRepository;

    @Transactional
    public ReceiptUploadResponse upload(
            Long organizationId,
            MultipartFile file) {

        if (organizationId == null ||
                organizationId <= 0) {

            throw new BadRequestException(
                    "Invalid organization ID");
        }

        OcrExtractionResponse extracted =
                ocrReceiptService.extract(file);

        String storedFileName =
                storageService.store(file);

        Receipt receipt = new Receipt();

        receipt.setOrganizationId(organizationId);

        receipt.setOriginalFileName(
                file.getOriginalFilename());

        receipt.setStoredFileName(storedFileName);

        receipt.setRawText(extracted.getRawText());

        receipt.setConfidence(extracted.getConfidence());

        receipt.setRequiresManualCheck(
                extracted.isRequiresManualCheck());

        receipt.setReviewed(false);

        Receipt saved = receiptRepository.save(receipt);

        return new ReceiptUploadResponse(
                toResponse(saved),
                extracted
        );
    }

    @Transactional(readOnly = true)
    public List<ReceiptResponse> getReceipts(
            Long organizationId) {

        return receiptRepository
                .findByOrganizationIdOrderByUploadedAtDesc(
                        organizationId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReceiptResponse getReceipt(
            Long id, Long organizationId) {

        Receipt receipt = receiptRepository
                .findByIdAndOrganizationId(
                        id, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Receipt not found"));

        return toResponse(receipt);
    }

    private ReceiptResponse toResponse(Receipt receipt) {

        return new ReceiptResponse(
                receipt.getId(),
                receipt.getOrganizationId(),
                receipt.getOriginalFileName(),
                receipt.getRawText(),
                receipt.getConfidence(),
                receipt.isRequiresManualCheck(),
                receipt.isReviewed(),
                receipt.getExpenseId(),
                receipt.getUploadedAt()
        );
    }
    @Transactional
    public ReceiptResponse reviewReceipt(
            Long receiptId,
            Long organizationId,
            ReceiptReviewRequest request) {

        Receipt receipt = receiptRepository
                .findReceiptForUpdate(
                        receiptId, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Receipt not found"));

        if (receipt.isReviewed() ||
                receipt.getExpenseId() != null) {

            throw new BadRequestException(
                    "Receipt has already been reviewed");
        }

        String category = java.util.List.of(
                        "Travel",
                        "Utilities",
                        "Software",
                        "Office Supplies",
                        "Meals",
                        "General"
                ).stream()
                .filter(c -> c.equalsIgnoreCase(
                        request.getCategory().strip()))
                .findFirst()
                .orElseThrow(() ->
                        new BadRequestException(
                                "Invalid expense category"));

        Expense expense = new Expense();

        expense.setOrganizationId(organizationId);

        expense.setVendor(request.getVendor().strip());

        expense.setAmount(request.getAmount());

        expense.setCategory(category);

        expense.setExpenseDate(request.getExpenseDate());

        expense.setDescription(request.getDescription());

        expense.setReceiptUrl(
                receipt.getStoredFileName());

        expense.setOcrConfidence(
                receipt.getConfidence());

        expense.setRequiresManualCheck(false);

        Expense savedExpense =
                expenseRepository.save(expense);

        receipt.setExpenseId(savedExpense.getId());

        receipt.setReviewed(true);

        receipt.setRequiresManualCheck(false);

        Receipt savedReceipt =
                receiptRepository.save(receipt);

        return toResponse(savedReceipt);
    }
}