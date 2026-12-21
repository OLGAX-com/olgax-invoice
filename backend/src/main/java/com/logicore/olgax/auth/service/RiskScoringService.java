package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.TrustedDevice;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.TrustedDeviceRepository;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.util.Optional;

/**
 * Provides the risk scoring service service for the Auth module.
 *
 * @author Olgax development team
 */
@Service
public class RiskScoringService {

    private final TrustedDeviceRepository trustedDeviceRepository;

/**
 * Executes the risk scoring service operation for this service.
 * @param trustedDeviceRepository input supplied for the operation
 */
    public RiskScoringService(TrustedDeviceRepository trustedDeviceRepository) {
        this.trustedDeviceRepository = trustedDeviceRepository;
    }

/**
 * Executes the assess operation for this service.
 * @param user input supplied for the operation
 * @param fingerprint input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @param location input supplied for the operation
 * @param localTime input supplied for the operation
 * @return the operation result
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
