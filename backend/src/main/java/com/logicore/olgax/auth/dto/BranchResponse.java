package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.Branch;

/**
 * API data contract for Branch Response used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record BranchResponse(
        Long id,
        String name,
        String code,
        String address,
        String phone,
        String timezone,
        boolean isDefault,
        boolean isActive,
        boolean active,
        boolean defaultBranch,
        Long organizationId) {

    public static BranchResponse from(Branch branch) {
        boolean active = branch.isActive();
        return new BranchResponse(
                branch.getId(),
                branch.getName(),
                branch.getCode(),
                branch.getAddress(),
                branch.getPhone(),
                branch.getTimezone(),
                branch.isDefault(),
                active,
                active,
                branch.isDefault(),
                branch.getOrganizationId());
    }
}
