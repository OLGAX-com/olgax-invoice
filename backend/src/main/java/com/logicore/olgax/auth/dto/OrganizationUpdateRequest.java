package com.logicore.olgax.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * API data contract for Organization Update Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record OrganizationUpdateRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 100) String taxId,
        @Size(min = 3, max = 3) String currency,
        @Size(max = 2000) String bankDetails,
        @Size(max = 1000) String address,
        @Email @Size(max = 255) String email,
        @Size(max = 50) String phone,
        @Size(max = 80) String timezone) {
}
