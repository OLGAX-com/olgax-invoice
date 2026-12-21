package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * API data contract for Password Reset Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record PasswordResetRequest(
        @Email @Size(max = 255) String email,
        RoleType role,
        @Size(min = 6, max = 6) @Pattern(regexp = "[0-9]{6}") String otp,
        @Size(min = 12, max = 72) String newPassword) {

    public PasswordResetRequest {
        role = role == null ? RoleType.ADMIN : role;
    }
}
