package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.Membership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data repository for Membership Repository, providing persistence and lookup operations for Module 1 records.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public interface MembershipRepository extends JpaRepository<Membership, Long> {
    boolean existsByOrganizationIdAndUserIdAndActiveTrue(Long organizationId, Long userId);

    Optional<Membership> findByOrganizationIdAndUserId(Long organizationId, Long userId);
}
