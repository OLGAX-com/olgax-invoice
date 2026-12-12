
package com.olgax.invoice.expense.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import com.olgax.invoice.expense.dto.ExpenseRequest;
import com.olgax.invoice.expense.dto.ExpenseResponse;
import com.olgax.invoice.expense.entity.Expense;
import com.olgax.invoice.expense.repository.ExpenseRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;

    private static final Set<String> CATEGORIES = Set.of(
            "Travel",
            "Utilities",
            "Software",
            "Office Supplies",
            "Meals",
            "General"
    );

    // Create expense
    @Transactional
    public ExpenseResponse createExpense(
            ExpenseRequest request) {

        Expense expense = new Expense();

        expense.setOrganizationId(
                request.getOrganizationId());

        applyRequest(expense, request);

        return toResponse(
                expenseRepository.save(expense));
    }

    // List and filter expenses
    @Transactional(readOnly = true)
    public List<ExpenseResponse> getExpenses(
            Long organizationId,
            String category,
            LocalDate from,
            LocalDate to) {

        if (from != null && to != null &&
                from.isAfter(to)) {

            throw new BadRequestException(
                    "From date cannot be after to date");
        }

        String normalizedCategory =
                category == null || category.isBlank()
                        ? null
                        : normalizeCategory(category);

        return expenseRepository
                .findByOrganizationIdOrderByExpenseDateDesc(
                        organizationId)
                .stream()
                .filter(e -> normalizedCategory == null ||
                        normalizedCategory.equals(
                                e.getCategory()))
                .filter(e -> from == null ||
                        !e.getExpenseDate().isBefore(from))
                .filter(e -> to == null ||
                        !e.getExpenseDate().isAfter(to))
                .map(this::toResponse)
                .toList();
    }

    // View expense details
    @Transactional(readOnly = true)
    public ExpenseResponse getExpenseById(
            Long id, Long organizationId) {

        return toResponse(
                findExpense(id, organizationId));
    }

    // Update expense
    @Transactional
    public ExpenseResponse updateExpense(
            Long id,
            Long organizationId,
            ExpenseRequest request) {

        Expense expense =
                findExpense(id, organizationId);

        if (!organizationId.equals(
                request.getOrganizationId())) {

            throw new BadRequestException(
                    "Organization ID cannot be changed");
        }

        applyRequest(expense, request);

        return toResponse(
                expenseRepository.saveAndFlush(expense));
    }

    // Delete expense
    @Transactional
    public void deleteExpense(
            Long id, Long organizationId) {

        Expense expense =
                findExpense(id, organizationId);

        expenseRepository.delete(expense);
    }

    // Calculate total expenses
    @Transactional(readOnly = true)
    public BigDecimal getTotalExpenses(
            Long organizationId,
            String category,
            LocalDate from,
            LocalDate to) {

        return getExpenses(
                organizationId, category, from, to)
                .stream()
                .map(ExpenseResponse::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Find an expense
    private Expense findExpense(
            Long id, Long organizationId) {

        return expenseRepository
                .findByIdAndOrganizationId(
                        id, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Expense not found"));
    }

    // Validate and normalize category
    private String normalizeCategory(String category) {

        if (category != null) {

            for (String allowed : CATEGORIES) {

                if (allowed.equalsIgnoreCase(
                        category.strip())) {

                    return allowed;
                }
            }
        }

        throw new BadRequestException(
                "Unsupported expense category");
    }

    // Apply request data
    private void applyRequest(
            Expense expense,
            ExpenseRequest request) {

        expense.setVendor(
                request.getVendor().strip());

        expense.setAmount(request.getAmount());

        expense.setCategory(
                normalizeCategory(request.getCategory()));

        expense.setExpenseDate(
                request.getExpenseDate());

        expense.setDescription(
                request.getDescription());
    }

    // Convert Entity to DTO
    private ExpenseResponse toResponse(Expense expense) {

        return new ExpenseResponse(
                expense.getId(),
                expense.getOrganizationId(),
                expense.getVendor(),
                expense.getAmount(),
                expense.getCategory(),
                expense.getExpenseDate(),
                expense.getDescription(),
                expense.getReceiptUrl(),
                expense.getOcrConfidence(),
                expense.isRequiresManualCheck(),
                expense.getCreatedAt(),
                expense.getUpdatedAt()
        );
    }
}
