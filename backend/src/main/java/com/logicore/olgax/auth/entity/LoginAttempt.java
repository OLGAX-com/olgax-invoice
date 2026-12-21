package com.logicore.olgax.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Persistent Module 1 data model for Login Attempt, representing authentication or organization-management state.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Entity
@Table(name = "login_attempts")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoginAttempt {

    public enum RiskLevel {
        LOW,
        HIGH
    }

    public enum VerificationResult {
        PASSED,
        FAILED,
        NOT_REQUIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 255)
    private String emailEntered;

    @Column(length = 45)
    private String ipAddress;

    @Column(length = 255)
    private String location;

    @Column(nullable = false, updatable = false)
    private LocalDateTime attemptedAt;

    @Column(nullable = false)
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RiskLevel riskLevel = RiskLevel.LOW;

    @Column(nullable = false)
    private boolean faceRequired;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VerificationResult verificationResult = VerificationResult.NOT_REQUIRED;

    @Column(length = 50)
    private String outcome;

    public static LoginAttempt create(
            User user,
            String emailEntered,
            String ipAddress,
            String location,
            int riskScore,
            RiskLevel riskLevel,
            boolean faceRequired,
            String outcome) {
        LoginAttempt attempt = new LoginAttempt();
        attempt.user = user;
        attempt.emailEntered = emailEntered;
        attempt.ipAddress = ipAddress;
        attempt.location = location;
        attempt.riskScore = riskScore;
        attempt.riskLevel = riskLevel;
        attempt.faceRequired = faceRequired;
        attempt.outcome = outcome;
        return attempt;
    }

    @PrePersist
    private void setAttemptedAt() {
        if (attemptedAt == null) {
            attemptedAt = LocalDateTime.now();
        }
        if (riskLevel == null) {
            riskLevel = RiskLevel.LOW;
        }
        if (verificationResult == null) {
            verificationResult = VerificationResult.NOT_REQUIRED;
        }
    }
}
