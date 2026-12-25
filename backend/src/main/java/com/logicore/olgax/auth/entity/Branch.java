package com.logicore.olgax.auth.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Persistent Module 1 data model for Branch, representing authentication or organization-management state.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Entity
@Table(name = "branches")
@Getter
@Setter
public class Branch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false, insertable = false, updatable = false)
    @JsonIgnore
    private Organization organization;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false)
    private boolean defaultBranch;

    @Column(nullable = false)
    private boolean active = true;

    @Column(length = 50)
    private String code;

    @Column(length = 1000)
    private String address;

    @Column(length = 50)
    private String phone;

    @Column(length = 80)
    private String timezone;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static Branch create(Long organizationId, String name) {
        Branch branch = new Branch();
        branch.organizationId = organizationId;
        branch.name = name;
        branch.active = true;
        branch.isActive = true;
        branch.isDefault = false;
        branch.createdAt = LocalDateTime.now();
        return branch;
    }

    public static Branch create(Organization organization, String name, boolean defaultBranch) {
        Branch branch = new Branch();
        branch.organization = organization;
        branch.organizationId = organization.getId();
        branch.name = name;
        branch.active = true;
        branch.isActive = true;
        branch.defaultBranch = defaultBranch;
        branch.isDefault = defaultBranch;
        branch.createdAt = LocalDateTime.now();
        return branch;
    }

    public void setDefaultBranch(boolean value) {
        defaultBranch = value;
        isDefault = value;
    }

    public void setIsDefault(boolean value) {
        isDefault = value;
        defaultBranch = value;
    }

    public void setIsActive(boolean value) {
        active = value;
        isActive = value;
    }

    public void setActive(boolean value) {
        active = value;
        isActive = value;
    }

    @PrePersist
    private void setDefaults() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        active = isActive;
        defaultBranch = isDefault;
    }

    @PreUpdate
    private void synchronizeLegacyFlags() {
        active = isActive;
        defaultBranch = isDefault;
    }

    public void close() {
        setActive(false);
    }
}
