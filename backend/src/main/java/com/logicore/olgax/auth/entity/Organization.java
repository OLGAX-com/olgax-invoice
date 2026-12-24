package com.logicore.olgax.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Persistent Module 1 data model for Organization, representing authentication or organization-management state.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Entity
@Table(name = "organizations")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Organization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 255)
    private String email;

    @Column(length = 50)
    private String phone;

    @Column(length = 1000)
    private String address;

    @Column(length = 1000)
    private String logoUrl;

    @Column(length = 3)
    private String currency;

    @Column(length = 80)
    private String timezone;

    @Column(length = 100)
    private String taxId;

    @Lob
    private String bankDetails;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static Organization create(String name, String email, String phone, String currency) {
        Organization organization = new Organization();
        organization.name = name;
        organization.email = email;
        organization.phone = phone;
        organization.currency = currency;
        return organization;
    }

    @PrePersist
    private void setCreatedAt() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
