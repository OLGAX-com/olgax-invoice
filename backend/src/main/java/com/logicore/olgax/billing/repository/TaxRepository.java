package com.logicore.olgax.billing.repository;

import com.logicore.olgax.billing.entity.Tax;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Provides persistence operations for Tax records. */
public interface TaxRepository extends JpaRepository<Tax, Long> {
    Optional<Tax> findByIdAndOrganizationId(Long id, Long organizationId);

    Optional<Tax> findFirstByOrganizationIdAndIsDefaultTrue(Long organizationId);

    List<Tax> findAllByOrganizationIdOrderByNameAsc(Long organizationId);
}
