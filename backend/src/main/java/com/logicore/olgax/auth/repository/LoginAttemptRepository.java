package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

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
