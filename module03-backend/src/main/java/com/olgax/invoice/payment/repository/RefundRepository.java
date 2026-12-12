
package com.olgax.invoice.payment.repository;

import com.olgax.invoice.payment.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface RefundRepository
        extends JpaRepository<Refund, Long> {

    List<Refund> findByPaymentIdOrderByCreatedAtDesc(
            Long paymentId);

    @Query("""
        SELECT SUM(r.amount)
        FROM Refund r
        WHERE r.payment.id = :paymentId
        """)
    BigDecimal getTotalRefundedAmount(
            @Param("paymentId") Long paymentId);
}
