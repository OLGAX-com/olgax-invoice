package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.payment.dto.ExpenseRequest;
import com.logicore.olgax.payment.dto.ExpenseResponse;
import com.logicore.olgax.payment.entity.Expense;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
public class ExpenseService {

    private static final Set<String> CATEGORIES = Set.of(
            "Travel", "Utilities", "Software", "Office Supplies", "Meals", "General");
    private static final BigDecimal OCR_REVIEW_THRESHOLD = new BigDecimal("0.7500");

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final OcrReceiptService ocrReceiptService;
    private final AuditLogService auditLogService;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            UserRepository userRepository,
            OcrReceiptService ocrReceiptService,
            AuditLogService auditLogService) {
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.ocrReceiptService = ocrReceiptService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> list(
            String email, String category, Boolean needsReview, LocalDate from, LocalDate to) {
        User actor = getActor(email);
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date must not be after end date");
        }
        String normalizedCategory = category == null || category.isBlank() ? null : category.trim();
        return expenseRepository.findOrganizationExpenses(
                        actor.getOrganization().getId(), normalizedCategory, needsReview, from, to)
                .stream().map(ExpenseResponse::from).toList();
    }

    @Transactional
    public ExpenseResponse create(String email, ExpenseRequest request, String ipAddress) {
        User actor = getActor(email);
        validateRequest(actor, request);
        Expense expense = Expense.create(actor.getOrganization());
        applyRequest(expense, request, request.receiptImageUrl());
        Expense saved = expenseRepository.save(expense);
        auditLogService.record(
                "EXPENSE_CREATED", actor, "Expense", saved.getId().toString(),
                ipAddress, null, null, saved.isRequiresManualCheck() ? "MANUAL_REVIEW" : "SUCCESS");
        return ExpenseResponse.from(saved);
    }

    @Transactional
    public ExpenseResponse update(String email, Long id, ExpenseRequest request, String ipAddress) {
        User actor = getActor(email);
        Expense expense = getExpense(actor.getOrganization().getId(), id);
        validateRequest(actor, request);
        String receiptUrl = request.receiptImageUrl() == null
                ? expense.getReceiptImageUrl() : request.receiptImageUrl();
        applyRequest(expense, request, receiptUrl);
        auditLogService.record(
                "EXPENSE_UPDATED", actor, "Expense", expense.getId().toString(),
                ipAddress, null, null, expense.isRequiresManualCheck() ? "MANUAL_REVIEW" : "SUCCESS");
        return ExpenseResponse.from(expense);
    }

    @Transactional
    public void delete(String email, Long id, String ipAddress) {
        User actor = getActor(email);
        Expense expense = getExpense(actor.getOrganization().getId(), id);
        String receiptUrl = expense.getReceiptImageUrl();
        auditLogService.record(
                "EXPENSE_DELETED", actor, "Expense", expense.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        expenseRepository.delete(expense);
        expenseRepository.flush();
        ocrReceiptService.deleteReceiptIfUnreferenced(email, receiptUrl);
    }

    private void validateRequest(User actor, ExpenseRequest request) {
        if (!CATEGORIES.contains(request.category().trim())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Category must be one of: " + String.join(", ", CATEGORIES));
        }
        if (request.expenseDate().isAfter(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expense date cannot be in the future");
        }
        ocrReceiptService.validateReceiptUrl(actor.getOrganization().getId(), request.receiptImageUrl());
    }

    private void applyRequest(Expense expense, ExpenseRequest request, String receiptImageUrl) {
        expense.setVendor(request.vendor().trim());
        expense.setAmount(request.amount());
        expense.setExpenseDate(request.expenseDate());
        expense.setCategory(request.category().trim());
        expense.setReceiptImageUrl(receiptImageUrl);
        expense.setOcrRawText(normalize(request.ocrRawText()));
        expense.setOcrConfidenceScore(request.ocrConfidenceScore());
        boolean lowConfidence = request.ocrConfidenceScore() != null
                && request.ocrConfidenceScore().compareTo(OCR_REVIEW_THRESHOLD) < 0;
        expense.setRequiresManualCheck(
                !request.reviewed() && (request.requiresManualCheck() || lowConfidence));
        expense.setNotes(normalize(request.notes()));
    }

    private Expense getExpense(Long organizationId, Long id) {
        return expenseRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense", "id", id));
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
