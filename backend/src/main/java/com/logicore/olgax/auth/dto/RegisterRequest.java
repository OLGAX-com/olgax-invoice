package com.logicore.olgax.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API data contract for Register Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record RegisterRequest(
        @NotBlank @Size(max = 200) String organizationName,
        @NotBlank @Size(max = 200) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 12, max = 72) String password,
        @Size(max = 50) String phone,
        @Size(max = 3) String currency) {
}
