package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for Organization Repository, providing persistence and lookup operations for Module 1 records.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
}
