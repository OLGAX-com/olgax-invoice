package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.dto.PasswordResetRequest;
import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.LoginAttemptRepository;
import com.logicore.olgax.auth.repository.OrganizationRepository;
import com.logicore.olgax.auth.repository.TrustedDeviceRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.config.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServicePasswordResetTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final EmailOtpService emailOtpService = mock(EmailOtpService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AuditLogService auditLogService = mock(AuditLogService.class);
    private final User user = User.create(
            Organization.create("Olgax", "admin@example.test", null, "USD"),
            "Administrator",
            "admin@example.test",
            "old-password-hash",
            null,
            RoleType.ADMIN);
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                mock(OrganizationRepository.class),
                mock(ClientRepository.class),
                userRepository,
                mock(TrustedDeviceRepository.class),
                mock(LoginAttemptRepository.class),
                passwordEncoder,
                mock(JwtService.class),
                mock(RiskScoringService.class),
                mock(FaceRecognitionService.class),
                auditLogService,
                emailOtpService);
        when(userRepository.findByEmailIgnoreCaseAndRole(user.getEmail(), RoleType.ADMIN))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.encode("new-password-value")).thenReturn("new-password-hash");
    }

    @Test
    void requestsOtpThroughEmailOtpService() {
        authService.requestPasswordReset(new PasswordResetRequest(
                user.getEmail(), RoleType.ADMIN, null, null));

        verify(emailOtpService).issuePasswordResetOtp(user);
    }

    @Test
    void verifiesOtpWithoutClearingIt() {
        user.setResetTokenHash("hashed-code");
        user.setResetTokenExpiry(LocalDateTime.now().plusMinutes(10));
        when(emailOtpService.matchesPasswordResetOtp(user, "123456")).thenReturn(true);

        authService.verifyPasswordResetOtp(new PasswordResetRequest(
                user.getEmail(), RoleType.ADMIN, "123456", null));

        assertEquals("hashed-code", user.getResetTokenHash());
    }

    @Test
    void rejectsExpiredOtp() {
        user.setResetTokenHash("hashed-code");
        user.setResetTokenExpiry(LocalDateTime.now().minusSeconds(1));
        when(emailOtpService.matchesPasswordResetOtp(user, "123456")).thenReturn(true);

        assertThrows(ResponseStatusException.class, () -> authService.verifyPasswordResetOtp(
                new PasswordResetRequest(user.getEmail(), RoleType.ADMIN, "123456", null)));
    }

    @Test
    void resetsPasswordAndRecordsAuditEvent() {
        ReflectionTestUtils.setField(user, "id", 42L);
        user.setResetTokenHash("hashed-code");
        user.setResetTokenExpiry(LocalDateTime.now().plusMinutes(10));
        when(emailOtpService.matchesPasswordResetOtp(user, "123456")).thenReturn(true);

        authService.resetPassword(new PasswordResetRequest(
                user.getEmail(), RoleType.ADMIN, "123456", "new-password-value"));

        assertEquals("new-password-hash", user.getPassword());
        assertNull(user.getResetTokenHash());
        assertNull(user.getResetTokenExpiry());
        verify(auditLogService).record(
                "PASSWORD_RESET", user, "User", "42", null, null, null, "PASSED");
    }
}
