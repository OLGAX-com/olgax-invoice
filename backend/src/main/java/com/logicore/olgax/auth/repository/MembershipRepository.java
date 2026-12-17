package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.Membership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MembershipRepository extends JpaRepository<Membership, Long> {
    boolean existsByOrganizationIdAndUserIdAndActiveTrue(Long organizationId, Long userId);

    Optional<Membership> findByOrganizationIdAndUserId(Long organizationId, Long userId);
}
