package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.dto.PasswordResetRequest;
import com.logicore.olgax.auth.dto.ChangePasswordRequest;
import com.logicore.olgax.auth.dto.UserProfileUpdateRequest;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
                emailOtpService, mock(AuthSessionService.class),
                mock(com.logicore.olgax.common.security.CurrentUserAccess.class));
        when(userRepository.findByEmailIgnoreCaseAndRole(user.getEmail(), RoleType.ADMIN))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.encode("new-password-value")).thenReturn("new-password-hash");
    }

    @Test
    void sendsAndPersistsOtpForTheSelectedAccount() {
        when(emailOtpService.generateOtp()).thenReturn("123456");
        LocalDateTime beforeRequest = LocalDateTime.now();
        user.setEmailVerified(true);

        authService.forgotPassword(new PasswordResetRequest(
                "  " + user.getEmail().toUpperCase() + "  ", null, null, null));

        var ordered = inOrder(userRepository, emailOtpService);
        ordered.verify(userRepository).saveAndFlush(user);
        ordered.verify(emailOtpService).sendPasswordResetOtpEmail(user.getEmail(), "123456", "Admin");
        assertEquals("123456", user.getOtpCode());
        assertTrue(user.getOtpExpiry().isAfter(beforeRequest.plusMinutes(9)));
        assertTrue(user.getOtpExpiry().isBefore(LocalDateTime.now().plusMinutes(11)));
    }

    @Test
    void passwordResetEmailUsesTheSelectedRoleLabel() {
        when(emailOtpService.generateOtp()).thenReturn("123456");
        for (RoleType role : new RoleType[] {RoleType.ADMIN, RoleType.CLIENT}) {
            User roleUser = User.create(
                    user.getOrganization(), role.name(), user.getEmail(),
                    "password-hash", null, role);
            when(userRepository.findByEmailIgnoreCaseAndRole(user.getEmail(), role))
                    .thenReturn(Optional.of(roleUser));
            authService.forgotPassword(new PasswordResetRequest(
                    user.getEmail(), role, null, null));
        }

        verify(emailOtpService).sendPasswordResetOtpEmail(user.getEmail(), "123456", "Admin");
        verify(emailOtpService).sendPasswordResetOtpEmail(user.getEmail(), "123456", "Client");
    }

    @Test
    void rejectsPasswordResetWhenTheSelectedRoleAccountDoesNotExist() {
        when(userRepository.findByEmailIgnoreCaseAndRole(user.getEmail(), RoleType.CLIENT))
                .thenReturn(Optional.empty());

        com.logicore.olgax.common.exception.ResourceNotFoundException exception = assertThrows(
                com.logicore.olgax.common.exception.ResourceNotFoundException.class,
                () -> authService.forgotPassword(new PasswordResetRequest(
                        user.getEmail(), RoleType.CLIENT, null, null)));

        assertEquals("Account not found. Please register first.", exception.getMessage());
        verifyNoInteractions(emailOtpService);
    }

    @Test
    void forgotPasswordDoesNotFallbackToAnotherRoleAccount() {
        when(userRepository.findByEmailIgnoreCaseAndRole(user.getEmail(), RoleType.CLIENT))
                .thenReturn(Optional.empty());
        when(userRepository.findAllByEmailIgnoreCase(user.getEmail())).thenReturn(java.util.List.of(user));

        assertThrows(com.logicore.olgax.common.exception.ResourceNotFoundException.class,
                () -> authService.forgotPassword(new PasswordResetRequest(
                        user.getEmail(), RoleType.CLIENT, null, null)));

        verifyNoInteractions(emailOtpService);
    }

    @Test
    void verifiesOtpWithoutClearingIt() {
        user.setOtpCode("123456");
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(10));

        authService.verifyPasswordResetOtp(new PasswordResetRequest(
                user.getEmail(), RoleType.ADMIN, "123456", null));

        assertEquals("123456", user.getOtpCode());
    }

    @Test
    void rejectsExpiredOtp() {
        user.setOtpCode("123456");
        user.setOtpExpiry(LocalDateTime.now().minusSeconds(1));

        assertThrows(ResponseStatusException.class, () -> authService.verifyPasswordResetOtp(
                new PasswordResetRequest(user.getEmail(), RoleType.ADMIN, "123456", null)));
    }

    @Test
    void resetsPasswordAndRecordsAuditEvent() {
        ReflectionTestUtils.setField(user, "id", 42L);
        user.setOtpCode("123456");
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(10));

        authService.resetPassword(new PasswordResetRequest(
                user.getEmail(), RoleType.ADMIN, "123456", "new-password-value"));

        assertEquals("new-password-hash", user.getPassword());
        assertNull(user.getOtpCode());
        assertNull(user.getOtpExpiry());
        assertNull(user.getResetTokenHash());
        assertNull(user.getResetTokenExpiry());
        verify(auditLogService).record(
                "PASSWORD_RESET", user, "User", "42", null, null, null, "PASSED");
    }

    @Test
    void profileAndPasswordUpdatesAreScopedToTheAuthenticatedRole() {
        User manager = User.create(
                user.getOrganization(), "Organization Manager", user.getEmail(),
                "manager-old-hash", null, RoleType.MANAGER);
        when(userRepository.findByEmailIgnoreCase(user.getEmail() + ":MANAGER")).thenCallRealMethod();
        when(userRepository.findByEmailIgnoreCaseAndRole(user.getEmail(), RoleType.MANAGER))
                .thenReturn(Optional.of(manager));
        when(passwordEncoder.matches("current-password", "manager-old-hash")).thenReturn(true);
        when(passwordEncoder.encode("new-password-value")).thenReturn("manager-new-hash");

        authService.updateProfile(
                user.getEmail() + ":MANAGER",
                new UserProfileUpdateRequest("Manager Display Name", null));
        authService.changePassword(
                user.getEmail() + ":MANAGER",
                new ChangePasswordRequest("current-password", "new-password-value"));

        assertEquals("Manager Display Name", manager.getFullName());
        assertEquals("manager-new-hash", manager.getPassword());
        assertEquals("Administrator", user.getFullName());
        assertEquals("old-password-hash", user.getPassword());
    }
}
