package com.logicore.olgax.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Persistent Module 1 data model for Audit Log, representing authentication or organization-management state.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(length = 100)
    private String targetEntity;

    @Column(length = 100)
    private String targetId;

    @Column(length = 45)
    private String ipAddress;

    @Column(length = 500)
    private String deviceInfo;

    @Column(length = 255)
    private String location;

    @Column(length = 30)
    private String verificationResult;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static AuditLog create(
            Organization organization,
            User user,
            String action,
            String targetEntity,
            String targetId,
            String ipAddress,
            String deviceInfo,
            String location,
            String verificationResult) {
        AuditLog log = new AuditLog();
        log.organization = organization;
        log.user = user;
        log.action = action;
        log.targetEntity = targetEntity;
        log.targetId = targetId;
        log.ipAddress = ipAddress;
        log.deviceInfo = deviceInfo;
        log.location = location;
        log.verificationResult = verificationResult;
        return log;
    }

    @PrePersist
    private void setCreatedAt() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
