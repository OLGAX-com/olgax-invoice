package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * Spring Data repository for Branch Repository, providing persistence and lookup operations for Module 1 records.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public interface BranchRepository extends JpaRepository<Branch, Long> {
    List<Branch> findAllByOrganizationIdOrderByDefaultBranchDescIdAsc(Long organizationId);

    java.util.Optional<Branch> findFirstByOrganizationIdAndDefaultBranchTrue(Long organizationId);

    long countByOrganizationIdAndIsActiveTrue(Long organizationId);

    @Query(value = """
            SELECT branch.* FROM branches branch
            JOIN membership_branches assignment ON assignment.organization_id = branch.organization_id
                AND assignment.branch_id = branch.id
            JOIN memberships membership ON membership.organization_id = assignment.organization_id
                AND membership.id = assignment.membership_id
            WHERE branch.organization_id = :organizationId AND membership.user_id = :userId AND membership.active
            ORDER BY branch.default_branch DESC, branch.id ASC
            """, nativeQuery = true)
    List<Branch> findAssignedBranches(Long organizationId, Long userId);
}
