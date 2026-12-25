
package com.logicore.olgax.payment.service;

import com.logicore.olgax.common.security.BranchScope;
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

/**
 * Provides the expense service service for the Payment module.
 *
 * @author Olgax development team
 */
@Service
public class ExpenseService {

    private static final Set<String> CATEGORIES = Set.of(
            "Travel", "Utilities", "Software",
            "Office Supplies", "Meals", "General");

    private static final BigDecimal OCR_REVIEW_THRESHOLD =
            new BigDecimal("0.7500");

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final OcrReceiptService ocrReceiptService;
    private final AuditLogService auditLogService;

/**
 * Executes the expense service operation for this service.
 * @param expenseRepository input supplied for the operation
 * @param userRepository input supplied for the operation
 * @param ocrReceiptService input supplied for the operation
 * @param auditLogService input supplied for the operation
 */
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

/**
 * Executes the list operation for this service.
 * @param email input supplied for the operation
 * @param category input supplied for the operation
 * @param needsReview input supplied for the operation
 * @param from input supplied for the operation
 * @param to input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<ExpenseResponse> list(
            String email,
            String category,
            Boolean needsReview,
            LocalDate from,
            LocalDate to) {

        User actor = getActor(email);

        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start date must not be after end date");
        }

        String normalizedCategory =
                category == null || category.isBlank()
                        ? null : normalizeCategory(category);

        return expenseRepository.findOrganizationExpenses(
                        actor.getOrganization().getId(),
                        normalizedCategory,
                        needsReview,
                        from,
                        to)
                .stream()
                .map(ExpenseResponse::from)
                .toList();
    }

/**
 * Executes the create operation for this service.
 * @param email input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public ExpenseResponse create(
            String email,
            ExpenseRequest request,
            String ipAddress) {

        User actor = getActor(email);

        Long branchId = request.branchId() == null
                ? BranchScope.branchForInsert()
                : request.branchId();

        validateRequest(actor, branchId, request);

        Expense expense = Expense.create(actor.getOrganization());

        expense.setBranchId(branchId);

        applyRequest(expense, request, request.receiptImageUrl());

        Expense saved = expenseRepository.save(expense);

        auditLogService.record(
                "EXPENSE_CREATED",
                actor,
                "Expense",
                saved.getId().toString(),
                ipAddress,
                null,
                null,
                saved.isRequiresManualCheck()
                        ? "MANUAL_REVIEW" : "SUCCESS");

        return ExpenseResponse.from(saved);
    }

/**
 * Executes the update operation for this service.
 * @param email input supplied for the operation
 * @param id input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public ExpenseResponse update(
            String email,
            Long id,
            ExpenseRequest request,
            String ipAddress) {

        User actor = getActor(email);

        Expense expense =
                getExpense(actor.getOrganization().getId(), id);

        validateRequest(actor, expense.getBranchId(), request);

        String receiptUrl = request.receiptImageUrl() == null
                ? expense.getReceiptImageUrl()
                : request.receiptImageUrl();

        applyRequest(expense, request, receiptUrl);

        auditLogService.record(
                "EXPENSE_UPDATED",
                actor,
                "Expense",
                expense.getId().toString(),
                ipAddress,
                null,
                null,
                expense.isRequiresManualCheck()
                        ? "MANUAL_REVIEW" : "SUCCESS");

        return ExpenseResponse.from(expense);
    }

/**
 * Executes the delete operation for this service.
 * @param email input supplied for the operation
 * @param id input supplied for the operation
 * @param ipAddress input supplied for the operation
 */
    @Transactional
    public void delete(
            String email,
            Long id,
            String ipAddress) {

        User actor = getActor(email);

        Expense expense =
                getExpense(actor.getOrganization().getId(), id);

        String receiptUrl = expense.getReceiptImageUrl();

        auditLogService.record(
                "EXPENSE_DELETED",
                actor,
                "Expense",
                expense.getId().toString(),
                ipAddress,
                null,
                null,
                "SUCCESS");

        expenseRepository.delete(expense);
        expenseRepository.flush();

        ocrReceiptService.deleteReceiptIfUnreferenced(
                email, receiptUrl);
    }

    private void validateRequest(
            User actor,
            Long branchId,
            ExpenseRequest request) {

        normalizeCategory(request.category());

        if (request.expenseDate().isAfter(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense date cannot be in the future");
        }

        if (request.paidOn() != null
                && request.paidOn().isAfter(LocalDate.now())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Settlement date cannot be in the future");
        }

        ocrReceiptService.validateReceiptUrl(
                actor,
                branchId,
                request.receiptImageUrl());
    }

    private void applyRequest(
            Expense expense,
            ExpenseRequest request,
            String receiptImageUrl) {

        expense.setVendor(request.vendor().trim());
        expense.setAmount(request.amount());
        expense.setExpenseDate(request.expenseDate());

        if (Boolean.FALSE.equals(request.paid())) {

            expense.setPaidOn(null);
            expense.setPaymentStatus(
                    Expense.PaymentStatus.UNPAID);

        } else if (request.paid() != null
                || expense.getId() == null) {

            expense.setPaidOn(
                    request.paidOn() == null
                            ? request.expenseDate()
                            : request.paidOn());

            expense.setPaymentStatus(
                    Expense.PaymentStatus.PAID);
        }

        expense.setCategory(
                normalizeCategory(request.category()));

        expense.setReceiptImageUrl(receiptImageUrl);
        expense.setOcrRawText(normalize(request.ocrRawText()));
        expense.setOcrConfidenceScore(
                request.ocrConfidenceScore());

        boolean lowConfidence =
                request.ocrConfidenceScore() != null
                        && request.ocrConfidenceScore()
                        .compareTo(OCR_REVIEW_THRESHOLD) < 0;

        expense.setRequiresManualCheck(
                !request.reviewed()
                        && (request.requiresManualCheck()
                        || lowConfidence));

        expense.setNotes(normalize(request.notes()));

        if (request.approvalStatus() != null
                && !request.approvalStatus().isBlank()) {

            try {
                expense.setApprovalStatus(
                        Expense.ApprovalStatus.valueOf(
                                request.approvalStatus()
                                        .trim()
                                        .toUpperCase()));

            } catch (IllegalArgumentException exception) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid expense approval status");
            }
        }
    }

    private Expense getExpense(Long organizationId, Long id) {

        return expenseRepository
                .findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Expense", "id", id));
    }

    private User getActor(String email) {

        return userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User", "email", email));
    }

    private String normalize(String value) {

        return value == null || value.isBlank()
                ? null : value.trim();
    }

    private String normalizeCategory(String category) {

        if (category != null) {

            for (String allowedCategory : CATEGORIES) {

                if (allowedCategory.equalsIgnoreCase(
                        category.strip())) {

                    return allowedCategory;
                }
            }
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Category must be one of: "
                        + String.join(", ", CATEGORIES));
    }
}
