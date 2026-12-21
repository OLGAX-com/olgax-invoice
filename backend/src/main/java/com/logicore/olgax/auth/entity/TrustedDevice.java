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
 * Persistent Module 1 data model for Trusted Device, representing authentication or organization-management state.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Entity
@Table(name = "trusted_devices")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TrustedDevice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 255)
    private String deviceFingerprint;

    @Column(length = 255)
    private String deviceName;

    @Column(length = 45)
    private String lastIp;

    @Column(length = 255)
    private String lastLocation;

    @Column(nullable = false)
    private boolean isTrusted;

    @Column(nullable = false, updatable = false)
    private LocalDateTime firstSeenAt;

    private LocalDateTime lastUsedAt;

    public static TrustedDevice create(
            User user, String fingerprint, String deviceName, String ipAddress, String location) {
        TrustedDevice device = new TrustedDevice();
        device.user = user;
        device.deviceFingerprint = fingerprint;
        device.deviceName = deviceName;
        device.lastIp = ipAddress;
        device.lastLocation = location;
        device.isTrusted = true;
        device.lastUsedAt = LocalDateTime.now();
        return device;
    }

    @PrePersist
    private void setFirstSeenAt() {
        if (firstSeenAt == null) {
            firstSeenAt = LocalDateTime.now();
        }
    }
}
