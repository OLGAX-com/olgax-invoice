package com.logicore.olgax.billing.repository;

import com.logicore.olgax.billing.entity.PricingItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PricingItemRepository extends JpaRepository<PricingItem, Long> {
    Optional<PricingItem> findByIdAndOrganizationId(Long id, Long organizationId);

    List<PricingItem> findAllByOrganizationIdOrderByNameAsc(Long organizationId);

    List<PricingItem> findAllByOrganizationIdAndIsActiveTrueOrderByNameAsc(Long organizationId);
}
