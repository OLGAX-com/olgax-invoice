package com.olgax.invoice.expense.repository;

import com.olgax.invoice.expense.entity.Receipt;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReceiptRepository
        extends JpaRepository<Receipt, Long> {

    List<Receipt> findByOrganizationIdOrderByUploadedAtDesc(
            Long organizationId);

    Optional<Receipt> findByIdAndOrganizationId(
            Long id, Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r FROM Receipt r
        WHERE r.id = :id
        AND r.organizationId = :organizationId
        """)
    Optional<Receipt> findReceiptForUpdate(
            @Param("id") Long id,
            @Param("organizationId") Long organizationId);
}