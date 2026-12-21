package com.logicore.olgax.auth.entity;

import com.logicore.olgax.billing.entity.Client;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Formula;

import java.time.LocalDateTime;

/**
 * Persistent Module 1 data model for Invitation Token, representing authentication or organization-management state.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Entity
@Table(name = "access_invitations")
@Getter
@Setter
public class InvitationToken {
    @Id
    @Column(name = "token_hash", nullable = false, unique = true, length = 64, columnDefinition = "CHAR(64)")
    private String token;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    private Client client;

    @Column(name = "full_name", nullable = false, length = 210)
    private String fullName;

    @Column(nullable = false, length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private RoleType invitedRole;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Formula("CASE WHEN accepted_at IS NOT NULL THEN TRUE ELSE FALSE END")
    private boolean accepted;
}
