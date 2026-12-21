package com.logicore.olgax.common.security;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;

import java.util.function.Supplier;

/**
 * Authorization utility for Branch Scope that enforces branch and tenant access boundaries in Module 1.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record BranchScope(Long organizationId, Long staffUserId, Long selectedBranchId, Long writeBranchId) {
    public static final String FILTER = "branchScope";
    public static final String CONDITION = """
            (:scopeOrganization = 0 OR (
                {alias}.organization_id = :scopeOrganization
                AND (:scopeBranch = 0 OR {alias}.branch_id = :scopeBranch)
                AND (:scopeStaffUser = 0 OR EXISTS (
                    SELECT 1 FROM membership_branches assignment
                    JOIN memberships membership ON membership.id = assignment.membership_id
                        AND membership.organization_id = assignment.organization_id
                    WHERE assignment.organization_id = {alias}.organization_id
                        AND assignment.branch_id = {alias}.branch_id
                        AND membership.user_id = :scopeStaffUser AND membership.active = TRUE
                ))
            ))
            """;

    public static BranchScope current() {
        // The authenticated context carries the resolved organization/branch scope so
        // downstream queries share the same tenant boundary established at request authentication.
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getDetails() instanceof BranchScope scope ? scope : null;
    }

    public static Long branchForInsert() {
        BranchScope scope = current();
        if (scope == null) {
            return 0L;
        }
        if (scope.writeBranchId == null) {
            throw new AccessDeniedException("An active branch assignment is required");
        }
        return scope.writeBranchId;
    }

    public static class OrganizationParameter implements Supplier<Long> {
        @Override
        public Long get() {
            BranchScope scope = current();
            return scope == null ? 0L : scope.organizationId;
        }
    }

    public static class StaffParameter implements Supplier<Long> {
        @Override
        public Long get() {
            BranchScope scope = current();
            return scope == null ? 0L : scope.staffUserId;
        }
    }

    public static class BranchParameter implements Supplier<Long> {
        @Override
        public Long get() {
            BranchScope scope = current();
            return scope == null || scope.selectedBranchId == null ? 0L : scope.selectedBranchId;
        }
    }
}
