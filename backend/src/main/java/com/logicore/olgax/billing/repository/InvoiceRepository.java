package com.logicore.olgax.billing.repository;

import com.logicore.olgax.billing.entity.Invoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Provides persistence operations for Invoice records. */
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    Optional<Invoice> findByIdAndOrganizationId(Long id, Long organizationId);

    Optional<Invoice> findByIdAndOrganizationIdAndClientId(Long id, Long organizationId, Long clientId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invoice from Invoice invoice where invoice.id = :id and invoice.organization.id = :organizationId")
    Optional<Invoice> findForPaymentByIdAndOrganizationId(
            @Param("id") Long id, @Param("organizationId") Long organizationId);

    Optional<Invoice> findFirstByOrganizationIdAndHashSignature(Long organizationId, String hashSignature);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Invoice> findByQuotationIdAndOrganizationId(Long quotationId, Long organizationId);

    List<Invoice> findAllByOrganizationIdAndClientIdOrderByIssueDateDesc(Long organizationId, Long clientId);

    List<Invoice> findAllByClientIdInOrderByIssueDateDesc(Collection<Long> clientIds);

    Optional<Invoice> findByIdAndClientIdIn(Long id, Collection<Long> clientIds);

    List<Invoice> findAllByOrganizationIdOrderByIssueDateDesc(Long organizationId);

    @Query("""
            select invoice.id from Invoice invoice
            where invoice.organization.id = :organizationId and invoice.status in :statuses
                and invoice.grandTotal > invoice.amountPaid
            order by invoice.id
            """)
    List<Long> findOutstandingInvoiceIds(@Param("organizationId") Long organizationId,
            @Param("statuses") Collection<Invoice.InvoiceStatus> statuses);

    List<Invoice> findAllByOrganizationIdAndClientIdAndStatusInOrderByIssueDateDesc(
            Long organizationId, Long clientId, Collection<Invoice.InvoiceStatus> statuses);

    List<Invoice> findAllByStatusAndDueDateBefore(Invoice.InvoiceStatus status, LocalDate date);

    boolean existsByOrganizationIdAndClientIdAndStatusNot(
            Long organizationId, Long clientId, Invoice.InvoiceStatus status);

    boolean existsByOrganizationIdAndClientId(Long organizationId, Long clientId);

    @Query("""
            select invoice from Invoice invoice
            where invoice.organization.id = :organizationId
              and (:status is null or invoice.status = :status)
              and (:clientId is null or invoice.client.id = :clientId)
              and (:search is null or lower(invoice.invoiceNumber) like :search or lower(invoice.client.name) like :search)
            order by invoice.issueDate desc, invoice.id desc
            """)
    Page<Invoice> findOrganizationInvoices(
            @Param("organizationId") Long organizationId,
            @Param("status") Invoice.InvoiceStatus status,
            @Param("clientId") Long clientId,
            @Param("search") String search,
            Pageable pageable);

    @Query("""
            select invoice from Invoice invoice
            where invoice.organization.id = :organizationId
              and invoice.client.id = :clientId
              and invoice.grandTotal = :grandTotal
              and invoice.issueDate between :startDate and :endDate
              and invoice.status <> :cancelledStatus
              and (:excludedId is null or invoice.id <> :excludedId)
            order by invoice.issueDate desc
            """)
    List<Invoice> findPotentialDuplicates(
            @Param("organizationId") Long organizationId,
            @Param("clientId") Long clientId,
            @Param("grandTotal") BigDecimal grandTotal,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("cancelledStatus") Invoice.InvoiceStatus cancelledStatus,
            @Param("excludedId") Long excludedId);
}
