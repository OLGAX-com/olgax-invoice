package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.Branch;

public record BranchResponse(
        Long id,
        String name,
        String code,
        String address,
        String phone,
        String timezone,
        boolean isDefault,
        boolean isActive,
        Long organizationId) {

    public static BranchResponse from(Branch branch) {
        return new BranchResponse(
                branch.getId(),
                branch.getName(),
                branch.getCode(),
                branch.getAddress(),
                branch.getPhone(),
                branch.getTimezone(),
                branch.isDefault(),
                branch.isActive(),
                branch.getOrganizationId());
    }
}
