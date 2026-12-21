package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.AuditLog;

import java.time.LocalDateTime;

/**
 * API data contract for Audit Log Response used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record AuditLogResponse(
        Long id,
        String action,
        String userName,
        String userEmail,
        String targetEntity,
        String targetId,
        String ipAddress,
        String deviceInfo,
        String location,
        String verificationResult,
        LocalDateTime createdAt) {

    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getAction(),
                log.getUser() == null ? "Unknown user" : log.getUser().getFullName(),
                log.getUser() == null ? null : log.getUser().getEmail(),
                log.getTargetEntity(),
                log.getTargetId(),
                log.getIpAddress(),
                log.getDeviceInfo(),
                log.getLocation(),
                log.getVerificationResult(),
                log.getCreatedAt());
    }
}
