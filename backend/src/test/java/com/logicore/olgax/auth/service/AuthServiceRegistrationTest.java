package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.dto.RegisterRequest;
import com.logicore.olgax.auth.dto.RegistrationResponse;
import com.logicore.olgax.auth.dto.ResendOtpRequest;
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
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceRegistrationTest {

    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final ClientRepository clientRepository = mock(ClientRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final TrustedDeviceRepository trustedDeviceRepository = mock(TrustedDeviceRepository.class);
    private final LoginAttemptRepository loginAttemptRepository = mock(LoginAttemptRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final EmailOtpService emailOtpService = mock(EmailOtpService.class);
    private AuthService authService;
    private User unverifiedUser;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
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
                emailOtpService,
                mock(JavaMailSender.class),
                "http://localhost:5173");
        unverifiedUser = User.create(
                Organization.create("Olgax", "admin@example.test", null, "USD"),
                "Administrator",
                "admin@example.test",
                "encoded-password",
                null,
                RoleType.ADMIN);
        when(userRepository.findByEmailIgnoreCaseAndRole(unverifiedUser.getEmail(), RoleType.ADMIN))
                .thenReturn(Optional.of(unverifiedUser));
    }

    @Test
    void registrationResendsOtpForAnExistingUnverifiedEmail() {
        RegistrationResponse response = authService.register(new RegisterRequest(
                "Olgax", "Administrator", unverifiedUser.getEmail(), "secure-password-123", null, "USD"));

        assertEquals("OTP_REQUIRED", response.status());
        assertEquals(unverifiedUser.getEmail(), response.email());
        assertEquals(
                "A new verification code has been sent to your email address.",
                response.message());
        verify(emailOtpService).issueOtp(unverifiedUser);
    }

    @Test
    void resendOtpReturnsOtpRequiredForAnExistingUnverifiedEmail() {
        RegistrationResponse response = authService.resendOtp(new ResendOtpRequest(unverifiedUser.getEmail()));

        assertEquals("OTP_REQUIRED", response.status());
        assertEquals(unverifiedUser.getEmail(), response.email());
        assertEquals(
                "A new verification code has been sent to your email address.",
                response.message());
        verify(emailOtpService).issueOtp(unverifiedUser);
    }
}
