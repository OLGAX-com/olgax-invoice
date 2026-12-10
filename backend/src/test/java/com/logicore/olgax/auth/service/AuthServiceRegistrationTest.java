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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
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
                emailOtpService);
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

    @Test
    void registrationCreatesAdminStaffAndLinkedClientAccounts() {
        when(userRepository.findByEmailIgnoreCaseAndRole(unverifiedUser.getEmail(), RoleType.ADMIN))
                .thenReturn(Optional.empty());
        when(organizationRepository.save(any(Organization.class))).thenAnswer(invocation -> {
            Organization organization = invocation.getArgument(0);
            ReflectionTestUtils.setField(organization, "id", 1L);
            return organization;
        });
        when(passwordEncoder.encode("secure-password-123")).thenReturn("same-password-hash");
        AtomicLong userId = new AtomicLong();
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User account = invocation.getArgument(0);
            ReflectionTestUtils.setField(account, "id", userId.incrementAndGet());
            return account;
        });
        when(clientRepository.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RegistrationResponse response = authService.register(new RegisterRequest(
                "Olgax", "Administrator", unverifiedUser.getEmail(), "secure-password-123", "+1-555-0101", "USD"));

        assertEquals("OTP_REQUIRED", response.status());
        org.mockito.ArgumentCaptor<User> accountCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(3)).save(accountCaptor.capture());
        List<User> accounts = accountCaptor.getAllValues();
        User admin = accounts.stream().filter(account -> account.getRole() == RoleType.ADMIN).findFirst().orElseThrow();
        User staff = accounts.stream().filter(account -> account.getRole() == RoleType.STAFF).findFirst().orElseThrow();
        User clientUser = accounts.stream().filter(account -> account.getRole() == RoleType.CLIENT).findFirst().orElseThrow();

        assertEquals("Administrator", admin.getFullName());
        assertEquals("Administrator (Staff)", staff.getFullName());
        assertEquals("Administrator (Client)", clientUser.getFullName());
        assertEquals("admin@example.test", staff.getEmail());
        assertEquals("admin@example.test", clientUser.getEmail());
        assertEquals("same-password-hash", admin.getPassword());
        assertEquals(admin.getPassword(), staff.getPassword());
        assertEquals(admin.getPassword(), clientUser.getPassword());
        assertSame(admin.getOrganization(), staff.getOrganization());
        assertSame(admin.getOrganization(), clientUser.getOrganization());
        assertFalse(admin.isEmailVerified());
        assertFalse(staff.isEmailVerified());
        assertFalse(clientUser.isEmailVerified());

        org.mockito.ArgumentCaptor<Client> clientCaptor = org.mockito.ArgumentCaptor.forClass(Client.class);
        verify(clientRepository).save(clientCaptor.capture());
        Client linkedClient = clientCaptor.getValue();
        assertSame(admin.getOrganization(), linkedClient.getOrganization());
        assertSame(clientUser, linkedClient.getPortalUser());
        assertEquals("Administrator", linkedClient.getName());
        assertEquals("admin@example.test", linkedClient.getEmail());
        verify(emailOtpService).issueOtp(admin);
    }

    @Test
    void emailVerificationActivatesAllCompanionAccounts() {
        ReflectionTestUtils.setField(unverifiedUser, "id", 1L);
        unverifiedUser.setOtpCode("123456");
        unverifiedUser.setOtpExpiry(LocalDateTime.now().plusMinutes(10));
        User staff = User.create(
                unverifiedUser.getOrganization(), "Administrator (Staff)", unverifiedUser.getEmail(),
                "encoded-password", null, RoleType.STAFF);
        User client = User.create(
                unverifiedUser.getOrganization(), "Administrator (Client)", unverifiedUser.getEmail(),
                "encoded-password", null, RoleType.CLIENT);
        when(userRepository.findAllByEmailIgnoreCase(unverifiedUser.getEmail()))
                .thenReturn(List.of(unverifiedUser, staff, client));

        authService.verifyEmailOtp(new com.logicore.olgax.auth.dto.VerifyEmailOtpRequest(
                unverifiedUser.getEmail(), "123456"));

        assertTrue(unverifiedUser.isEmailVerified());
        assertTrue(staff.isEmailVerified());
        assertTrue(client.isEmailVerified());
        assertNull(unverifiedUser.getOtpCode());
        assertNull(unverifiedUser.getOtpExpiry());
        verify(userRepository).saveAll(anyList());
    }
}
