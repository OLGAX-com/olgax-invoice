package com.logicore.olgax.payment.repository;

import com.logicore.olgax.payment.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    Optional<Expense> findByIdAndOrganizationId(Long id, Long organizationId);

    boolean existsByOrganizationIdAndReceiptImageUrl(Long organizationId, String receiptImageUrl);

    boolean existsByOrganizationIdAndBranchIdAndReceiptImageUrl(Long organizationId, Long branchId, String receiptImageUrl);

    @Query(value = """
            SELECT COUNT(*) FROM expenses
                WHERE organization_id = :organizationId AND receipt_image_url = :receiptImageUrl
            """, nativeQuery = true)
    long countReceiptReferencesAcrossBranches(Long organizationId, String receiptImageUrl);

    List<Expense> findAllByOrganizationIdOrderByExpenseDateDesc(Long organizationId);

    List<Expense> findAllByOrganizationIdAndCategoryIgnoreCaseOrderByExpenseDateDesc(
            Long organizationId, String category);

    List<Expense> findAllByOrganizationIdAndRequiresManualCheckTrueOrderByExpenseDateDesc(Long organizationId);

    List<Expense> findAllByOrganizationIdAndExpenseDateBetweenOrderByExpenseDateDesc(
            Long organizationId, LocalDate from, LocalDate to);

    List<Expense> findAllByOrganizationIdAndPaidOnBetweenOrderByPaidOnDesc(
            Long organizationId, LocalDate from, LocalDate to);

    @Query("""
            select expense from Expense expense
            where expense.organization.id = :organizationId
              and (:category is null or lower(expense.category) = lower(:category))
              and (:needsReview is null or expense.requiresManualCheck = :needsReview)
              and (:fromDate is null or expense.expenseDate >= :fromDate)
              and (:toDate is null or expense.expenseDate <= :toDate)
            order by expense.expenseDate desc, expense.id desc
            """)
    List<Expense> findOrganizationExpenses(
            @Param("organizationId") Long organizationId,
            @Param("category") String category,
            @Param("needsReview") Boolean needsReview,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);
}
