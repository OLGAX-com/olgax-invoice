package com.logicore.olgax.billing.entity;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.User;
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
 * Provides the client entity for the Billing module.
 *
 * @author Olgax development team
 */
@Entity
@Table(name = "clients")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Client {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "portal_user_id")
    private User portalUser;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 255)
    private String email;

    @Column(length = 50)
    private String phone;

    @Column(length = 1000)
    private String address;

    @Column(length = 100)
    private String taxNo;

    @Column(nullable = false)
    private int latePaymentCount;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private boolean archived;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static Client create(
            Organization organization,
            String name,
            String email,
            String phone,
            String address,
            String taxNo) {
        Client client = new Client();
        client.organization = organization;
        client.name = name;
        client.email = email;
        client.phone = phone;
        client.address = address;
        client.taxNo = taxNo;
        return client;
    }

    @PrePersist
    private void setDefaults() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        active = !archived;
    }

    public boolean isActive() {
        return active && !archived;
    }

    public void setActive(boolean active) {
        this.active = active;
        this.archived = !active;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
        this.active = !archived;
    }
}
