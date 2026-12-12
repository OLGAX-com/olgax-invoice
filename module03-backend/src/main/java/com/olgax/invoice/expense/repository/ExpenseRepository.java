
package com.olgax.invoice.expense.repository;

import com.olgax.invoice.expense.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExpenseRepository
        extends JpaRepository<Expense, Long> {

    List<Expense> findByOrganizationIdOrderByExpenseDateDesc(
            Long organizationId);

    Optional<Expense> findByIdAndOrganizationId(
            Long id, Long organizationId);
}
