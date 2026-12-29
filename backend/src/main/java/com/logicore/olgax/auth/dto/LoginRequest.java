package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API data contract for Login Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record LoginRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 72) String password,
        RoleType role,
        @NotBlank @Size(max = 255) String deviceFingerprint,
        @Size(max = 255) String deviceName,
        @Size(max = 255) String location) {
    public LoginRequest {
        role = role == null ? RoleType.ADMIN : role;
    }
}
