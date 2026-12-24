package com.logicore.olgax.auth.dto;

/**
 * API data contract for Registration Response used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record RegistrationResponse(
        String status,
        String email,
        String message) {
}
