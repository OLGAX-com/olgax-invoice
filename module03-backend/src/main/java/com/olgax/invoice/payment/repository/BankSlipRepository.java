package com.olgax.invoice.payment.repository;

import com.olgax.invoice.payment.entity.BankSlip;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BankSlipRepository
        extends JpaRepository<BankSlip, Long> {

    List<BankSlip> findByOrganizationIdOrderByUploadedAtDesc(
            Long organizationId);

    Optional<BankSlip> findByIdAndOrganizationId(
            Long id, Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b FROM BankSlip b
        WHERE b.id = :id
        AND b.organizationId = :organizationId
        """)
    Optional<BankSlip> findForUpdate(
            @Param("id") Long id,
            @Param("organizationId") Long organizationId);
}