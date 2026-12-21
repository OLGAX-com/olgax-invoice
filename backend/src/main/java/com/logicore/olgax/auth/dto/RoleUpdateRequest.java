package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.NotNull;

/**
 * API data contract for Role Update Request used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record RoleUpdateRequest(@NotNull RoleType role) {
}
