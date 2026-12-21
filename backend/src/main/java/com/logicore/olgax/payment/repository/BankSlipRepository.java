
package com.logicore.olgax.payment.repository;

import com.logicore.olgax.payment.entity.BankSlip;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BankSlipRepository
        extends JpaRepository<BankSlip, Long> {

    List<BankSlip> findAllByOrganizationIdOrderByUploadedAtDesc(
            Long organizationId);

    List<BankSlip> findAllByOrganizationIdAndClientIdOrderByUploadedAtDesc(
            Long organizationId,
            Long clientId);

    Optional<BankSlip> findByIdAndOrganizationId(
            Long id,
            Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b FROM BankSlip b
        WHERE b.id = :id
        AND b.organizationId = :organizationId
        """)
    Optional<BankSlip> findForReview(
            @Param("id") Long id,
            @Param("organizationId") Long organizationId);
}
