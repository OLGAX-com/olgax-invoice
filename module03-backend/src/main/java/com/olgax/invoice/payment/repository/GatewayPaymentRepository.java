package com.olgax.invoice.payment.repository;

import com.olgax.invoice.payment.entity.GatewayPayment;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface GatewayPaymentRepository
        extends JpaRepository<GatewayPayment, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT g FROM GatewayPayment g
        WHERE g.orderId = :orderId
        """)
    Optional<GatewayPayment> findForUpdate(
            @Param("orderId") String orderId);

    Optional<GatewayPayment>
    findByOrderIdAndOrganizationId(
            String orderId,
            Long organizationId);
}