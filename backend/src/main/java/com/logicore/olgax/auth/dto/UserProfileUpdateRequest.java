package com.logicore.olgax.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API data contract for User Profile Update Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record UserProfileUpdateRequest(
        @NotBlank @Size(max = 210) String fullName,
        @Size(max = 50) String phone) {
}
