package com.logicore.olgax.auth.dto;

import java.util.List;

/**
 * API data contract for Audit Summary Response used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record AuditSummaryResponse(
        long totalLogins,
        long highRiskBlocked,
        long enrolledUsers,
        List<AuditLogResponse> logs,
        long totalPages,
        long totalItems) {
}
