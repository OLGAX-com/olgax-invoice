package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.TrustedDevice;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.TrustedDeviceRepository;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.util.Optional;

/**
 * Module 1 security and domain service for Risk Scoring Service workflows, including authentication, session, organization, branch, invitation, risk, or audit behavior.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class RiskScoringService {

    private final TrustedDeviceRepository trustedDeviceRepository;

/**
 * Executes the risk scoring service operation for Module 1.
 * @param trustedDeviceRepository the trusted device repository used to complete this operation
 */
    public RiskScoringService(TrustedDeviceRepository trustedDeviceRepository) {
        this.trustedDeviceRepository = trustedDeviceRepository;
    }

/**
 * Executes the assess operation for Module 1.
 * @param user the user used to complete this operation
 * @param fingerprint the fingerprint used to complete this operation
 * @param ipAddress the ip address used to complete this operation
 * @param location the location used to complete this operation
 * @param localTime the local time used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    public RiskAssessment assess(
            User user,
            String fingerprint,
            String ipAddress,
            String location,
            LocalTime localTime) {
        Optional<TrustedDevice> device = trustedDeviceRepository
                .findByUserIdAndDeviceFingerprint(user.getId(), fingerprint)
                .filter(TrustedDevice::isTrusted);
        int score = 0;
        // Scores are additive: unknown devices, changed location/IP, and unusual hours
        // are combined into a 0-100 risk value, with 60 as the high-risk threshold.
        if (device.isEmpty()) {
            score += 50;
        } else {
            TrustedDevice trustedDevice = device.get();
            if (isChanged(trustedDevice.getLastIp(), ipAddress)) {
                score += 35;
            }
            if (isChanged(trustedDevice.getLastLocation(), location)) {
                score += 20;
            }
        }
        if (localTime.isBefore(LocalTime.of(5, 0)) || !localTime.isBefore(LocalTime.of(23, 0))) {
            score += 20;
        }
        score = Math.min(100, score);
        return new RiskAssessment(score, score >= 60 ? Level.HIGH : Level.LOW, device.orElse(null));
    }

    private boolean isChanged(String previous, String current) {
        return previous != null && !previous.isBlank()
                && current != null && !current.isBlank()
                && !previous.equalsIgnoreCase(current);
    }

    public enum Level {
        LOW,
        HIGH
    }

    public record RiskAssessment(int score, Level level, TrustedDevice trustedDevice) {
    }
}
