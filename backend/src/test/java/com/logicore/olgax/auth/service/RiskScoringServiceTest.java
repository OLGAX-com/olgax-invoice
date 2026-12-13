package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.TrustedDevice;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.TrustedDeviceRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RiskScoringServiceTest {

    private final TrustedDeviceRepository trustedDeviceRepository = mock(TrustedDeviceRepository.class);
    private final RiskScoringService service = new RiskScoringService(trustedDeviceRepository);
    private final User user = createUser();

    @Test
    void treatsNewDeviceAtOrdinaryTimeAsLowRisk() {
        when(trustedDeviceRepository.findByUserIdAndDeviceFingerprint(7L, "new-device"))
                .thenReturn(Optional.empty());

        RiskScoringService.RiskAssessment assessment = service.assess(
                user, "new-device", "192.0.2.10", "UTC", LocalTime.NOON);

        assertEquals(50, assessment.score());
        assertEquals(RiskScoringService.Level.LOW, assessment.level());
    }

    @Test
    void requiresFaceWhenTrustedDeviceAlsoChangesLocationAndLoginTimeIsUnusual() {
        TrustedDevice trustedDevice = TrustedDevice.create(
                user, "trusted-device", "Browser", "192.0.2.10", "UTC");
        when(trustedDeviceRepository.findByUserIdAndDeviceFingerprint(7L, "trusted-device"))
                .thenReturn(Optional.of(trustedDevice));

        RiskScoringService.RiskAssessment assessment = service.assess(
                user, "trusted-device", "198.51.100.10", "Europe/Paris", LocalTime.of(23, 30));

        assertEquals(75, assessment.score());
        assertEquals(RiskScoringService.Level.HIGH, assessment.level());
    }

    private static User createUser() {
        User user = User.create(
                Organization.create("Olgax", "admin@example.test", null, "USD"),
                "Administrator",
                "admin@example.test",
                "encoded-password",
                null,
                RoleType.ADMIN);
        user.setId(7L);
        return user;
    }
}
