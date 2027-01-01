package com.logicore.olgax.billing.repository;

import com.logicore.olgax.billing.entity.Discount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Provides persistence operations for Discount records. */
public interface DiscountRepository extends JpaRepository<Discount, Long> {
    Optional<Discount> findByIdAndOrganizationId(Long id, Long organizationId);

    List<Discount> findAllByOrganizationIdOrderByNameAsc(Long organizationId);

    List<Discount> findAllByOrganizationIdAndIsActiveTrueOrderByNameAsc(Long organizationId);
}
