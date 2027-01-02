package com.logicore.olgax.billing.repository;

import com.logicore.olgax.billing.entity.Quotation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

/** Provides persistence operations for Quotation records. */
public interface QuotationRepository extends JpaRepository<Quotation, Long> {
    Optional<Quotation> findByIdAndOrganizationId(Long id, Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quotation q where q.id = :id and q.organization.id = :organizationId")
    Optional<Quotation> lockByIdAndOrganizationId(Long id, Long organizationId);

    List<Quotation> findAllByOrganizationIdOrderByIssueDateDesc(Long organizationId);

    boolean existsByOrganizationIdAndClientId(Long organizationId, Long clientId);

    List<Quotation> findAllByClientIdInAndStatusInOrderByIssueDateDesc(
            Collection<Long> clientIds, Collection<Quotation.QuotationStatus> statuses);

    @Query("""
            select quotation from Quotation quotation
            where quotation.organization.id = :organizationId
              and (:status is null or quotation.status = :status)
            order by quotation.issueDate desc, quotation.id desc
            """)
    Page<Quotation> findOrganizationQuotations(
            @Param("organizationId") Long organizationId,
            @Param("status") Quotation.QuotationStatus status,
            Pageable pageable);
}
