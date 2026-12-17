package com.olgax.invoice.payment.repository;

import com.olgax.invoice.payment.entity.Payment;
import com.olgax.invoice.payment.entity.PaymentMethod;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository
        extends JpaRepository<Payment, Long> {

    List<Payment> findByOrganizationIdOrderByPaidAtDesc(
            Long organizationId);

    Optional<Payment> findByIdAndOrganizationId(
            Long id, Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p FROM Payment p
        WHERE p.id = :id
        AND p.organizationId = :organizationId
        """)
    Optional<Payment> findPaymentForUpdate(
            @Param("id") Long id,
            @Param("organizationId") Long organizationId);

    List<Payment> findByOrganizationIdAndInvoiceId(
            Long organizationId, Long invoiceId);

    boolean existsByOrganizationIdAndMethodAndReferenceIgnoreCase(
            Long organizationId,
            PaymentMethod method,
            String reference);

    boolean existsByOrganizationIdAndMethodInAndReferenceIgnoreCase(
            Long organizationId,
            List<PaymentMethod> methods,
            String reference);
}