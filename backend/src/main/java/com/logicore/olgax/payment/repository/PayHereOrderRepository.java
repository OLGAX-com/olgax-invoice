package com.logicore.olgax.payment.repository;

import com.logicore.olgax.payment.entity.PayHereOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PayHereOrderRepository
        extends JpaRepository<PayHereOrder, Long> {

    Optional<PayHereOrder>
    findByOrderIdAndOrganizationIdAndClientId(
            String orderId,
            Long organizationId,
            Long clientId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o FROM PayHereOrder o
            WHERE o.orderId = :orderId
            """)
    Optional<PayHereOrder> findForUpdateByOrderId(
            @Param("orderId") String orderId
    );
}