package com.olgax.invoice.payment.repository;

import com.olgax.invoice.payment.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository
        extends JpaRepository<Refund, Long> {
}