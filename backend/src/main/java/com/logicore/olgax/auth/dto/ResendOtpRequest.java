package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * API data contract for Resend Otp Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record ResendOtpRequest(@NotBlank @Email String email, RoleType role) {
    public ResendOtpRequest(String email) {
        this(email, RoleType.ADMIN);
    }

    public ResendOtpRequest {
        role = role == null ? RoleType.ADMIN : role;
    }
}
