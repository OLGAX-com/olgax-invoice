package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * API data contract for Verify Email Otp Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record VerifyEmailOtpRequest(
        @NotBlank @Email String email,
        @NotBlank @Pattern(regexp = "\\d{6}", message = "OTP must be a 6-digit number") String otp,
        RoleType role) {
    public VerifyEmailOtpRequest(String email, String otp) {
        this(email, otp, RoleType.ADMIN);
    }

    public VerifyEmailOtpRequest {
        role = role == null ? RoleType.ADMIN : role;
    }
}
