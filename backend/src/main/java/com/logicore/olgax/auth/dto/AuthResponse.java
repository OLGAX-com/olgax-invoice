package com.logicore.olgax.auth.dto;

/**
 * API data contract for Auth Response used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record AuthResponse(
        Status status,
        String token,
        String refreshToken,
        String challengeToken,
        UserResponse user) {
    public enum Status {
        SUCCESS,
        FACE_REQUIRED
    }
}
