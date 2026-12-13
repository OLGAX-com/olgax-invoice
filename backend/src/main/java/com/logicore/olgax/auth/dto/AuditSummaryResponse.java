package com.logicore.olgax.auth.dto;

import java.util.List;

public record AuditSummaryResponse(
        long totalLogins,
        long highRiskBlocked,
        long enrolledUsers,
        List<AuditLogResponse> logs,
        long totalPages,
        long totalItems) {
}
