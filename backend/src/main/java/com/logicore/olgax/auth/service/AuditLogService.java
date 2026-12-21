package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.dto.AuditLogResponse;
import com.logicore.olgax.auth.dto.AuditSummaryResponse;
import com.logicore.olgax.auth.entity.AuditLog;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.AuditLogRepository;
import com.logicore.olgax.auth.repository.LoginAttemptRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Module 1 security and domain service for Audit Log Service workflows, including authentication, session, organization, branch, invitation, risk, or audit behavior.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final LoginAttemptRepository loginAttemptRepository;
    private final UserRepository userRepository;

    public AuditLogService(
            AuditLogRepository auditLogRepository,
            LoginAttemptRepository loginAttemptRepository,
            UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.loginAttemptRepository = loginAttemptRepository;
        this.userRepository = userRepository;
    }

    public void record(
            String action,
            User user,
            String targetEntity,
            String targetId,
            String ipAddress,
            String deviceInfo,
            String location,
            String verificationResult) {
        auditLogRepository.save(AuditLog.create(
                user.getOrganization(), user, action, targetEntity, targetId,
                ipAddress, deviceInfo, location, verificationResult));
    }

    public AuditSummaryResponse summary(
            Long organizationId,
            String action,
            LocalDate from,
            LocalDate to,
            int page,
            int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("The start date must not be after the end date");
        }
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<AuditLog> result = auditLogRepository.findOrganizationLogs(
                organizationId,
                action == null || action.isBlank() ? null : action,
                from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay(),
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<AuditLogResponse> logs = result.getContent().stream().map(AuditLogResponse::from).toList();
        LocalDateTime periodStart = LocalDate.now().minusDays(30).atStartOfDay();
        long totalLogins = auditLogRepository.countByOrganizationIdAndActionAndCreatedAtAfter(
                organizationId, "LOGIN_SUCCESS", periodStart);
        long highRiskBlocked = loginAttemptRepository
                .countByUserOrganizationIdAndRiskLevelAndOutcomeAndAttemptedAtAfter(
                        organizationId,
                        com.logicore.olgax.auth.entity.LoginAttempt.RiskLevel.HIGH,
                        "FACE_FAILED",
                        periodStart);
        long enrolledUsers = userRepository.countByOrganizationIdAndFaceEnrolledTrue(organizationId);
        return new AuditSummaryResponse(
                totalLogins, highRiskBlocked, enrolledUsers, logs, result.getTotalPages(), result.getTotalElements());
    }
}
