package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Spring Data repository for Login Attempt Repository, providing persistence and lookup operations for Module 1 records.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {
    long countByUserIdAndRiskLevelAndAttemptedAtAfter(
            Long userId, LoginAttempt.RiskLevel riskLevel, LocalDateTime attemptedAfter);

    List<LoginAttempt> findTop20ByUserIdOrderByAttemptedAtDesc(Long userId);

    long countByUserOrganizationIdAndRiskLevelAndAttemptedAtAfter(
            Long organizationId, LoginAttempt.RiskLevel riskLevel, LocalDateTime attemptedAfter);

    long countByUserOrganizationIdAndRiskLevelAndOutcomeAndAttemptedAtAfter(
            Long organizationId,
            LoginAttempt.RiskLevel riskLevel,
            String outcome,
            LocalDateTime attemptedAfter);
}
