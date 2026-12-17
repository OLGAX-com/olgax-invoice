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
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.config.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
        AuthSessionService sessions = mock(AuthSessionService.class);
        when(sessions.open(any(User.class), org.mockito.ArgumentMatchers.isNull()))
                .thenReturn(new AuthSessionService.Tokens("access", "refresh"));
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
                emailOtpService, sessions,
                mock(com.logicore.olgax.common.security.CurrentUserAccess.class));
        unverifiedUser = User.create(
                Organization.create("Olgax", "admin@example.test", null, "USD"),
                "Administrator",
                "admin@example.test",
                "encoded-password",
                null,
                RoleType.ADMIN);
        ReflectionTestUtils.setField(unverifiedUser.getOrganization(), "id", 1L);
        ReflectionTestUtils.setField(unverifiedUser, "id", 1L);
        AtomicLong userId = new AtomicLong(1L);
        when(emailOtpService.generateOtp()).thenReturn("123456");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User account = invocation.getArgument(0);
            if (account.getId() == null) {
                ReflectionTestUtils.setField(account, "id", userId.incrementAndGet());
            }
            return account;
        });
        when(userRepository.saveAllAndFlush(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.findByEmailIgnoreCaseAndRole(unverifiedUser.getEmail(), RoleType.ADMIN))
                .thenReturn(Optional.of(unverifiedUser));
    }

    @Test
    void registrationReusesAnUnverifiedOwner() {
        RegistrationResponse response = authService.register(new RegisterRequest(
                "Olgax", "Administrator", " ADMIN@example.test ", "secure-password-123", null, "USD"));

        assertEquals("OTP_REQUIRED", response.status());
        assertEquals(unverifiedUser.getEmail(), response.email());
        assertEquals(
                "A verification code has been sent to your email address.",
                response.message());
        verify(organizationRepository, never()).saveAndFlush(any(Organization.class));
        org.mockito.ArgumentCaptor<User> accountCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(accountCaptor.capture());
        verify(userRepository).saveAllAndFlush(anyList());
        verify(emailOtpService).sendRegistrationOtpEmail(unverifiedUser.getEmail(), "123456");
        List<User> roleAccounts = accountCaptor.getAllValues();
        assertEquals(List.of(RoleType.ADMIN),
                roleAccounts.stream().map(User::getRole).toList());
        assertTrue(roleAccounts.stream().allMatch(account -> !account.isEmailVerified()
                && "123456".equals(account.getOtpCode())
                && account.getOtpExpiry() != null
                && account.getStatus() == User.UserStatus.ACTIVE));
    }

    @Test
    void resendOtpRotatesOnlyTheOwnerCode() {
        User client = User.create(
                unverifiedUser.getOrganization(), "Administrator (Client)", unverifiedUser.getEmail(),
                "encoded-password", null, RoleType.CLIENT);
        when(userRepository.findByEmailIgnoreCaseAndRole(unverifiedUser.getEmail(), RoleType.CLIENT))
                .thenReturn(Optional.of(client));
        when(userRepository.findAllByEmailIgnoreCase(unverifiedUser.getEmail()))
                .thenReturn(List.of(unverifiedUser, client));

        RegistrationResponse response = authService.resendOtp(new ResendOtpRequest(unverifiedUser.getEmail()));

        assertEquals("OTP_REQUIRED", response.status());
        assertEquals(unverifiedUser.getEmail(), response.email());
        assertEquals(
                "A new verification code has been sent to your email address.",
                response.message());
        verify(userRepository).saveAllAndFlush(List.of(unverifiedUser));
        verify(emailOtpService).sendRegistrationOtpEmail(unverifiedUser.getEmail(), "123456");
        assertEquals("123456", unverifiedUser.getOtpCode());
        assertNull(client.getOtpCode());
    }

    @Test
    void registrationCreatesOnlyTheOwner() {
        when(userRepository.findByEmailIgnoreCaseAndRole(unverifiedUser.getEmail(), RoleType.ADMIN))
                .thenReturn(Optional.empty());
        when(organizationRepository.saveAndFlush(any(Organization.class))).thenAnswer(invocation -> {
            Organization organization = invocation.getArgument(0);
            ReflectionTestUtils.setField(organization, "id", 1L);
            return organization;
        });
        when(passwordEncoder.encode("secure-password-123")).thenReturn("same-password-hash");

        RegistrationResponse response = authService.register(new RegisterRequest(
                "Olgax", "Administrator", " ADMIN@example.test ", "secure-password-123", "+1-555-0101", "USD"));

        assertEquals("OTP_REQUIRED", response.status());
        org.mockito.ArgumentCaptor<User> accountCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(accountCaptor.capture());
        List<User> accounts = accountCaptor.getAllValues();
        User admin = accounts.stream().filter(account -> account.getRole() == RoleType.ADMIN).findFirst().orElseThrow();
        assertEquals("Administrator", admin.getFullName());
        assertEquals("admin@example.test", admin.getEmail());
        assertEquals("same-password-hash", admin.getPassword());
        assertFalse(admin.isEmailVerified());
        assertTrue(accounts.stream().allMatch(account -> "123456".equals(account.getOtpCode())
                && account.getOtpExpiry() != null
                && account.getStatus() == User.UserStatus.ACTIVE));
        verify(passwordEncoder).encode("secure-password-123");

        verify(clientRepository, never()).save(any(Client.class));
        verify(emailOtpService).sendRegistrationOtpEmail("admin@example.test", "123456");
    }

    @Test
    void emailVerificationActivatesOnlyTheOwner() {
        unverifiedUser.setOtpCode("123456");
        unverifiedUser.setOtpExpiry(LocalDateTime.now().plusMinutes(10));
        unverifiedUser.setStatus(User.UserStatus.LOCKED);
        User client = User.create(
                unverifiedUser.getOrganization(), "Administrator (Client)", unverifiedUser.getEmail(),
                "encoded-password", null, RoleType.CLIENT);
        client.setStatus(User.UserStatus.LOCKED);
        client.setOtpCode("123456");
        client.setOtpExpiry(LocalDateTime.now().plusMinutes(10));
        when(userRepository.findAllByEmailIgnoreCase(unverifiedUser.getEmail()))
                .thenReturn(List.of(unverifiedUser, client));

        var response = authService.verifyEmailOtp(new com.logicore.olgax.auth.dto.VerifyEmailOtpRequest(
                " ADMIN@example.test ", "123456"));

        assertTrue(unverifiedUser.isEmailVerified());
        assertFalse(client.isEmailVerified());
        assertEquals(User.UserStatus.ACTIVE, unverifiedUser.getStatus());
        assertEquals(User.UserStatus.LOCKED, client.getStatus());
        assertNull(unverifiedUser.getOtpCode());
        assertNull(unverifiedUser.getOtpExpiry());
        assertEquals(RoleType.ADMIN, response.user().role());
        verify(userRepository).saveAndFlush(unverifiedUser);
    }
}
