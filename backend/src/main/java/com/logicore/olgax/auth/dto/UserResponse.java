package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        RoleType role,
        Long organizationId,
        String organizationName,
        String currency,
        boolean faceEnrolled) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getOrganization().getId(),
                user.getOrganization().getName(),
                user.getOrganization().getCurrency(),
                user.isFaceEnrolled());
    }
}
