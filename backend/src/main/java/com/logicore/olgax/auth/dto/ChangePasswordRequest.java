package com.logicore.olgax.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API data contract for Change Password Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 12, max = 72) String newPassword) {
}
