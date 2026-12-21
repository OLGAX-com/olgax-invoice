package com.logicore.olgax.auth.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;
import java.time.LocalDateTime;

/**
 * Persistent Module 1 data model for Membership, representing authentication or organization-management state.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Entity
@Table(name = "memberships")
@Getter
@Setter
public class Membership {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false, insertable = false, updatable = false)
    @JsonIgnore
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, insertable = false, updatable = false)
    private User user;

    @Column(nullable = false)
    private boolean active;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private RoleType role;

    @Column(nullable = false)
    private boolean allBranchesAccess;

    @ElementCollection
    @CollectionTable(name = "membership_permitted_branches", joinColumns = @jakarta.persistence.JoinColumn(name = "membership_id"))
    @Column(name = "branch_id")
    private Set<Long> permittedBranchIds = new HashSet<>();

    @Column(length = 20)
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static Membership create(Organization organization, User user, RoleType role) {
        Membership membership = new Membership();
        membership.organization = organization;
        membership.organizationId = organization.getId();
        membership.user = user;
        membership.userId = user.getId();
        membership.role = role;
        membership.active = true;
        membership.allBranchesAccess = role == RoleType.ADMIN;
        membership.status = "ACTIVE";
        membership.createdAt = LocalDateTime.now();
        return membership;
    }
}
