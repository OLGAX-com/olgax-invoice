package com.logicore.olgax.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API data contract for Face Verify Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record FaceVerifyRequest(
        @Size(max = 128) String challengeToken,
        @NotBlank @Size(max = 32768) String embeddingBase64) {
}
