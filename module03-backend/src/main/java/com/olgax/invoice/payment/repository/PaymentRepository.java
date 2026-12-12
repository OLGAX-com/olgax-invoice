
package com.olgax.invoice.payment.repository;

import com.olgax.invoice.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository
        extends JpaRepository<Payment, Long> {

    List<Payment> findByOrganizationIdOrderByPaidAtDesc(
            Long organizationId);

    Optional<Payment> findByIdAndOrganizationId(
            Long id, Long organizationId);
}
