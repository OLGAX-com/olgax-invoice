package com.logicore.olgax.payment.repository;

import com.logicore.olgax.payment.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findByOrganizationIdAndInvoiceIdAndRequestKey(Long organizationId, Long invoiceId, String requestKey);
    Optional<Payment> findByIdAndOrganizationId(Long id, Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from Payment payment where payment.id = :id and payment.organization.id = :organizationId")
    Optional<Payment> findForUpdateByIdAndOrganizationId(
            @Param("id") Long id, @Param("organizationId") Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findFirstByOrganizationIdAndGatewayReferenceAndPaymentMethodOrderByIdDesc(
            Long organizationId, String gatewayReference, Payment.PaymentMethod paymentMethod);

    boolean existsByGatewayReference(String gatewayReference);

    List<Payment> findAllByOrganizationIdOrderByPaymentDateDesc(Long organizationId);

    List<Payment> findAllByOrganizationIdAndInvoiceIdOrderByPaymentDateDesc(Long organizationId, Long invoiceId);

    List<Payment> findAllByOrganizationIdAndInvoiceClientIdOrderByPaymentDateDesc(
            Long organizationId, Long clientId);

    List<Payment> findAllByOrganizationIdAndStatusOrderByPaymentDateDesc(
            Long organizationId, Payment.PaymentStatus status);

    List<Payment> findAllByOrganizationIdAndIsAnomalyTrueAndStatusOrderByPaymentDateDesc(
            Long organizationId, Payment.PaymentStatus status);

    @Query("""
            select case when count(payment) > 0 then true else false end from Payment payment
            where payment.organization.id = :organizationId
              and (payment.gatewayReference = :reference or payment.gatewayReferenceEvidence = :reference)
              and (:excludedId is null or payment.id <> :excludedId)
            """)
    boolean existsByOrganizationAndGatewayReferenceValue(
            @Param("organizationId") Long organizationId,
            @Param("reference") String reference,
            @Param("excludedId") Long excludedId);

    @Query("""
            select avg(payment.amount) from Payment payment
            where payment.organization.id = :organizationId
              and payment.status in :statuses
              and payment.isAnomaly = false
            """)
    Optional<BigDecimal> averageAmountByOrganizationAndStatusIn(
            @Param("organizationId") Long organizationId,
            @Param("statuses") Collection<Payment.PaymentStatus> statuses);

    @Query("""
            select coalesce(sum(payment.amount), 0) from Payment payment
            where payment.organization.id = :organizationId
              and payment.originalPayment.id = :originalPaymentId
              and payment.status = :status
            """)
    BigDecimal sumRefundsByOriginalPayment(
            @Param("organizationId") Long organizationId,
            @Param("originalPaymentId") Long originalPaymentId,
            @Param("status") Payment.PaymentStatus status);
}
