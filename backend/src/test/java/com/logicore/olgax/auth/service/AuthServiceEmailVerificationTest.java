package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.dto.LoginRequest;
import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.LoginAttemptRepository;
import com.logicore.olgax.auth.repository.OrganizationRepository;
import com.logicore.olgax.auth.repository.TrustedDeviceRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.config.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceEmailVerificationTest {

    @Test
    void blocksLoginWithTheEmailVerificationMessageWhenPasswordIsCorrect() {
        OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
        ClientRepository clientRepository = mock(ClientRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        TrustedDeviceRepository trustedDeviceRepository = mock(TrustedDeviceRepository.class);
        LoginAttemptRepository loginAttemptRepository = mock(LoginAttemptRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthService service = new AuthService(
                organizationRepository,
                clientRepository,
                userRepository,
                trustedDeviceRepository,
                loginAttemptRepository,
                passwordEncoder,
                mock(JwtService.class),
                mock(RiskScoringService.class),
                mock(FaceRecognitionService.class),
                mock(AuditLogService.class),
                mock(EmailOtpService.class),
                mock(JavaMailSender.class),
                "http://localhost:5173");
        User user = User.create(
                Organization.create("Olgax", "admin@example.test", null, "USD"),
                "Administrator",
                "admin@example.test",
                "encoded-password",
                null,
                RoleType.ADMIN);
        when(userRepository.findByEmailIgnoreCaseAndRole(user.getEmail(), RoleType.ADMIN))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "encoded-password")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.login(
                        new LoginRequest(
                                user.getEmail(), "correct-password", RoleType.ADMIN,
                                "device-fingerprint", null, null),
                        "192.0.2.10"));

        assertEquals(
                "Please verify your email address with the OTP sent to your inbox before logging in.",
                exception.getReason());
    }
}
