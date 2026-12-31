package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.dto.AuthResponse;
import com.logicore.olgax.auth.dto.ChangePasswordRequest;
import com.logicore.olgax.auth.dto.FaceVerifyRequest;
import com.logicore.olgax.auth.dto.LoginRequest;
import com.logicore.olgax.auth.dto.PasswordResetRequest;
import com.logicore.olgax.auth.dto.RegistrationResponse;
import com.logicore.olgax.auth.dto.ResendOtpRequest;
import com.logicore.olgax.auth.dto.RegisterRequest;
import com.logicore.olgax.auth.dto.UserProfileUpdateRequest;
import com.logicore.olgax.auth.dto.UserResponse;
import com.logicore.olgax.auth.dto.VerifyEmailOtpRequest;
import com.logicore.olgax.auth.dto.RegisterClientRequest;
import com.logicore.olgax.auth.entity.LoginAttempt;
import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.TrustedDevice;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.LoginAttemptRepository;
import com.logicore.olgax.auth.repository.OrganizationRepository;
import com.logicore.olgax.auth.repository.TrustedDeviceRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.repository.BranchRepository;
import com.logicore.olgax.auth.repository.MembershipRepository;
import com.logicore.olgax.auth.entity.Branch;
import com.logicore.olgax.auth.entity.Membership;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.common.security.CurrentUserAccess;
import com.logicore.olgax.config.JwtService;
import io.jsonwebtoken.JwtException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module 1 security and domain service for Auth Service workflows, including authentication, session, organization, branch, invitation, risk, or audit behavior.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class AuthService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthService.class);
    private static final String INVALID_CREDENTIALS = "Invalid email or password";
    private final OrganizationRepository organizationRepository;
    private final ClientRepository clientRepository;
    private final UserRepository userRepository;
    private final TrustedDeviceRepository trustedDeviceRepository;
    private final LoginAttemptRepository loginAttemptRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RiskScoringService riskScoringService;
    private final FaceRecognitionService faceRecognitionService;
    private final AuditLogService auditLogService;
    private final EmailOtpService emailOtpService;
    private final AuthSessionService sessions;
    private final CurrentUserAccess currentUserAccess;
    private final String dummyPasswordHash;
    private final Map<String, Challenge> challenges = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private BranchRepository branchRepository;

    @Autowired(required = false)
    private MembershipRepository membershipRepository;

/**
 * Executes the auth service operation for Module 1.
 * @param organizationRepository the organization repository used to complete this operation
 * @param clientRepository the client repository used to complete this operation
 * @param userRepository the user repository used to complete this operation
 * @param trustedDeviceRepository the trusted device repository used to complete this operation
 * @param loginAttemptRepository the login attempt repository used to complete this operation
 * @param passwordEncoder the password encoder used to complete this operation
 * @param jwtService the jwt service used to complete this operation
 * @param riskScoringService the risk scoring service used to complete this operation
 * @param faceRecognitionService the face recognition service used to complete this operation
 * @param auditLogService the audit log service used to complete this operation
 * @param emailOtpService the email otp service used to complete this operation
 * @param sessions the sessions used to complete this operation
 * @param currentUserAccess the current user access used to complete this operation
 */
    public AuthService(
            OrganizationRepository organizationRepository,
            ClientRepository clientRepository,
            UserRepository userRepository,
            TrustedDeviceRepository trustedDeviceRepository,
            LoginAttemptRepository loginAttemptRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RiskScoringService riskScoringService,
            FaceRecognitionService faceRecognitionService,
            AuditLogService auditLogService,
            EmailOtpService emailOtpService, AuthSessionService sessions, CurrentUserAccess currentUserAccess) {
        this.organizationRepository = organizationRepository;
        this.clientRepository = clientRepository;
        this.userRepository = userRepository;
        this.trustedDeviceRepository = trustedDeviceRepository;
        this.loginAttemptRepository = loginAttemptRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.riskScoringService = riskScoringService;
        this.faceRecognitionService = faceRecognitionService;
        this.auditLogService = auditLogService;
        this.emailOtpService = emailOtpService;
        this.sessions = sessions;
        this.currentUserAccess = currentUserAccess;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

/**
 * Executes the register operation for Module 1.
 * @param request the request used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        User admin = userRepository.findByEmailIgnoreCaseAndRole(email, RoleType.ADMIN).orElse(null);
        if (admin != null && admin.isEmailVerified()) {
            throw new IllegalArgumentException("An account with this email already exists. Please sign in.");
        }
        Organization organization = admin == null ? null : admin.getOrganization();
        if (organization == null) {
            Organization requestedOrganization = Organization.create(
                    request.organizationName().trim(),
                    email,
                    normalize(request.phone()),
                    normalize(request.currency()) == null ? "USD" : normalize(request.currency()));
            requestedOrganization.setTimezone("UTC");
            organization = organizationRepository.saveAndFlush(requestedOrganization);
        }
        ensureDefaultBranch(organization);

        String fullName = request.fullName().trim();
        String phone = normalize(request.phone());
        String encodedPassword = passwordEncoder.encode(request.password());
        admin = saveRegistrationAccount(
                organization, fullName, email, encodedPassword, phone, RoleType.ADMIN);
        ensureMembership(organization, admin, RoleType.ADMIN);
        issueRegistrationOtp(email, List.of(admin));
        auditLogService.record(
                "REGISTER", admin, "Organization", organization.getId().toString(),
                null, null, null, "SUCCESS");
        return new RegistrationResponse(
                "OTP_REQUIRED",
                email,
                "A verification code has been sent to your email address.");
    }

/**
 * Executes the verify email otp operation for Module 1.
 * @param request the request used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public AuthResponse verifyEmailOtp(VerifyEmailOtpRequest request) {
        String email = request.email().trim().toLowerCase();
        RoleType role = request.role();
        User admin = userRepository.findByEmailIgnoreCaseAndRole(email, role)
                .orElseThrow(this::invalidEmailOtp);
        if (admin.isEmailVerified() || request.otp() == null || !request.otp().matches("[0-9]{6}")
                || !request.otp().equals(admin.getOtpCode()) || admin.getOtpExpiry() == null
                || !admin.getOtpExpiry().isAfter(LocalDateTime.now())) {
            throw invalidEmailOtp();
        }

        admin.setEmailVerified(true);
        admin.setStatus(User.UserStatus.ACTIVE);
        admin.setOtpCode(null);
        admin.setOtpExpiry(null);
        userRepository.saveAndFlush(admin);
        if (role == RoleType.CLIENT) {
            linkClientRecords(admin);
        }
        auditLogService.record(
                "EMAIL_VERIFIED", admin, "User", admin.getId().toString(),
                null, null, null, "SUCCESS");
        return createAuthenticatedResponse(admin);
    }

/**
 * Executes the register client operation for Module 1.
 * @param request the request used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public RegistrationResponse registerClient(RegisterClientRequest request) {
        String email = request.email().trim().toLowerCase();
        var existingClientUser = userRepository.findByEmailIgnoreCaseAndRole(email, RoleType.CLIENT).orElse(null);
        if (existingClientUser != null) {
            linkClientRecords(existingClientUser);
            if (existingClientUser.isEmailVerified()) {
                throw new IllegalArgumentException("An account with this email already exists. Please sign in.");
            }
            existingClientUser.setFullName(request.fullName().trim());
            existingClientUser.setPasswordHash(passwordEncoder.encode(request.password()));
            existingClientUser.setStatus(User.UserStatus.ACTIVE);
            issueRegistrationOtp(email, List.of(existingClientUser));
            return new RegistrationResponse(
                    "OTP_REQUIRED", email, "A verification code has been sent to your email address.");
        }

        Organization organization = Organization.create(
                request.companyName().trim(), email, null, "USD");
        organization.setTimezone("UTC");
        organization = organizationRepository.saveAndFlush(organization);
        ensureDefaultBranch(organization);

        User clientUser = User.create(
                organization, request.fullName().trim(), email,
                passwordEncoder.encode(request.password()), null, RoleType.CLIENT);
        clientUser.setStatus(User.UserStatus.ACTIVE);
        clientUser.setEmailVerified(false);
        clientUser = userRepository.saveAndFlush(clientUser);
        ensureMembership(organization, clientUser, RoleType.CLIENT);

        linkClientRecords(clientUser);
        Client client = Client.create(organization, request.companyName().trim(), email, null, null, null);
        client.setPortalUser(clientUser);
        clientRepository.saveAndFlush(client);

        issueRegistrationOtp(email, List.of(clientUser));
        auditLogService.record("CLIENT_REGISTERED", clientUser, "Client", client.getId().toString(),
                null, null, null, "SUCCESS");
        return new RegistrationResponse(
                "OTP_REQUIRED", email, "A verification code has been sent to your email address.");
    }

    private void linkClientRecords(User clientUser) {
        if (clientUser.getRole() != RoleType.CLIENT || clientUser.getEmail() == null) {
            return;
        }
        for (Client client : clientRepository.findAllByEmailIgnoreCase(clientUser.getEmail().trim())) {
            if (client.getPortalUser() == null) {
                client.setPortalUser(clientUser);
                clientRepository.save(client);
            }
        }
    }

/**
 * Executes the resend otp operation for Module 1.
 * @param request the request used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public RegistrationResponse resendOtp(ResendOtpRequest request) {
        String email = request.email().trim().toLowerCase();
        RoleType role = request.role();
        User user = userRepository.findByEmailIgnoreCaseAndRole(email, role)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No account exists with this email address"));
        if (user.isEmailVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "This email address has already been verified");
        }

        issueRegistrationOtp(email, List.of(user));
        return new RegistrationResponse(
                "OTP_REQUIRED",
                email,
                "A new verification code has been sent to your email address.");
    }

/**
 * Executes the login operation for Module 1.
 * @param request the request used to complete this operation
 * @param ipAddress the ip address used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional(noRollbackFor = {ResponseStatusException.class, IllegalStateException.class})
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String email = request.email().trim().toLowerCase();
        RoleType requestedRole = request.role() == null ? RoleType.ADMIN : request.role();
        User user = userRepository.findByEmailIgnoreCaseAndRole(email, requestedRole).orElse(null);
        if (user == null) {
            throw new ResourceNotFoundException("Account not found. Please create an account first.");
        }
        if (!user.isEmailVerified()) {
            issueRegistrationOtp(email, List.of(user));
            loginAttemptRepository.save(LoginAttempt.create(
                    user, email, ipAddress, request.location(), 0, LoginAttempt.RiskLevel.LOW,
                    false, "EMAIL_UNVERIFIED"));
            throw new IllegalStateException(
                    "Email not verified yet. A new 6-digit OTP has been sent to your email.");
        }
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            loginAttemptRepository.save(LoginAttempt.create(
                    user, email, ipAddress, request.location(), 0, LoginAttempt.RiskLevel.LOW,
                    false, "FAILED"));
            throw new BadCredentialsException("Invalid email or password.");
        }
        if (!user.isEnabled()) {
            loginAttemptRepository.save(LoginAttempt.create(
                    user, email, ipAddress, request.location(), 0, LoginAttempt.RiskLevel.LOW,
                    false, "FAILED"));
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
        }

        RiskScoringService.RiskAssessment assessment = riskScoringService.assess(
                user, request.deviceFingerprint(), ipAddress, request.location(), LocalTime.now());
        boolean faceRequired = assessment.level() == RiskScoringService.Level.HIGH;
        LoginAttempt attempt = loginAttemptRepository.save(LoginAttempt.create(
                user,
                email,
                ipAddress,
                request.location(),
                assessment.score(),
                faceRequired ? LoginAttempt.RiskLevel.HIGH : LoginAttempt.RiskLevel.LOW,
                faceRequired,
                faceRequired ? "FACE_REQUIRED" : "SUCCESS"));

        if (faceRequired) {
            auditLogService.record(
                    "LOGIN_HIGH_RISK", user, "LoginAttempt", attempt.getId().toString(),
                    ipAddress, request.deviceName(), request.location(), "REQUIRED");
            challenges.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(LocalDateTime.now()));
            String challengeToken = UUID.randomUUID().toString();
            challenges.put(challengeToken, new Challenge(
                    user.getId(),
                    attempt.getId(),
                    request.deviceFingerprint(),
                    request.deviceName(),
                    request.location(),
                    ipAddress,
                    LocalDateTime.now().plusMinutes(5)));
            return new AuthResponse(
                    AuthResponse.Status.FACE_REQUIRED, null, null, challengeToken, UserResponse.from(user));
        }

        trustDevice(user, assessment.trustedDevice(), request, ipAddress);
        auditLogService.record(
                "LOGIN_SUCCESS", user, "LoginAttempt", attempt.getId().toString(),
                ipAddress, request.deviceName(), request.location(), "NOT_REQUIRED");
        return createAuthenticatedResponse(user);
    }

/**
 * Executes the verify face operation for Module 1.
 * @param request the request used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse verifyFace(FaceVerifyRequest request) {
        if (request.challengeToken() == null || request.challengeToken().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Face verification challenge is invalid or expired");
        }
        Challenge challenge = challenges.remove(request.challengeToken());
        if (challenge == null || challenge.expiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Face verification challenge is invalid or expired");
        }
        User user = userRepository.findById(challenge.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS));
        LoginAttempt attempt = loginAttemptRepository.findById(challenge.attemptId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS));

        boolean verified = faceRecognitionService.verify(user, request.embeddingBase64());
        if (!verified) {
            attempt.setVerificationResult(LoginAttempt.VerificationResult.FAILED);
            attempt.setOutcome("FACE_FAILED");
            auditLogService.record(
                    "FACE_FAILED", user, "LoginAttempt", attempt.getId().toString(),
                    challenge.ipAddress(), challenge.deviceName(), challenge.location(), "FAILED");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Face verification did not match");
        }

        attempt.setVerificationResult(LoginAttempt.VerificationResult.PASSED);
        attempt.setOutcome("SUCCESS");
        LoginRequest deviceDetails = new LoginRequest(
                user.getEmail(), "unused-password-value", user.getRole(), challenge.deviceFingerprint(),
                challenge.deviceName(), challenge.location());
        TrustedDevice trustedDevice = trustedDeviceRepository
                .findByUserIdAndDeviceFingerprint(user.getId(), challenge.deviceFingerprint())
                .filter(TrustedDevice::isTrusted)
                .orElse(null);
        trustDevice(user, trustedDevice, deviceDetails, challenge.ipAddress());
        auditLogService.record(
                "FACE_PASSED", user, "LoginAttempt", attempt.getId().toString(),
                challenge.ipAddress(), challenge.deviceName(), challenge.location(), "PASSED");
        auditLogService.record(
                "LOGIN_SUCCESS", user, "LoginAttempt", attempt.getId().toString(),
                challenge.ipAddress(), challenge.deviceName(), challenge.location(), "PASSED");
        return createAuthenticatedResponse(user);
    }

/**
 * Executes the forgot password operation for Module 1.
 * @param request the request used to complete this operation
 */
    @Transactional
    public void forgotPassword(PasswordResetRequest request) {
        require(request.email(), "Email is required");
        String email = request.email().trim().toLowerCase();
        User user = findPasswordResetUser(request);
        RoleType targetRole = user.getRole();
        String otp = emailOtpService.generateOtp();
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(EmailOtpService.OTP_EXPIRY_MINUTES));
        user.setResetTokenHash(null);
        user.setResetTokenExpiry(null);
        userRepository.saveAndFlush(user);
        String label = roleLabel(targetRole);
        emailOtpService.sendPasswordResetOtpEmail(user.getEmail(), otp, label);
        LOGGER.info("[FORGOT PASSWORD OTP SENT] Role: {} | Email: {}", targetRole, user.getEmail());
    }

/**
 * Executes the verify password reset otp operation for Module 1.
 * @param request the request used to complete this operation
 */
    @Transactional(readOnly = true)
    public void verifyPasswordResetOtp(PasswordResetRequest request) {
        require(request.email(), "Email is required");
        require(request.otp(), "Verification code is required");
        User user = findPasswordResetUser(request);
        if (!isPasswordResetOtpValid(user, request.otp())) {
            throw invalidPasswordResetRequest();
        }
    }

/**
 * Executes the reset password operation for Module 1.
 * @param request the request used to complete this operation
 */
    @Transactional
    public void resetPassword(PasswordResetRequest request) {
        require(request.email(), "Email is required");
        require(request.otp(), "Verification code is required");
        require(request.newPassword(), "New password is required");
        User user = findPasswordResetUser(request);
        if (!isPasswordResetOtpValid(user, request.otp())) {
            throw invalidPasswordResetRequest();
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setEmailVerified(true);
        user.setOtpCode(null);
        user.setOtpExpiry(null);
        user.setResetTokenHash(null);
        user.setResetTokenExpiry(null);
        auditLogService.record(
                "PASSWORD_RESET", user, "User", user.getId().toString(),
                null, null, null, "PASSED");
        sessions.revokeAll(user);
    }

/**
 * Executes the change password operation for Module 1.
 * @param email the email used to complete this operation
 * @param request the request used to complete this operation
 */
    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        User user = getUser(email);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        sessions.revokeAll(user);
    }

/**
 * Executes the update profile operation for Module 1.
 * @param email the email used to complete this operation
 * @param request the request used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public UserResponse updateProfile(String email, UserProfileUpdateRequest request) {
        User user = getUser(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(normalize(request.phone()));
        return UserResponse.from(user);
    }

/**
 * Executes the current user operation for Module 1.
 * @param email the email used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional(readOnly = true)
    public UserResponse currentUser(String email) {
        return UserResponse.from(getUser(email));
    }

/**
 * Executes the enroll face operation for Module 1.
 * @param email the email used to complete this operation
 * @param request the request used to complete this operation
 * @param ipAddress the ip address used to complete this operation
 */
    @Transactional
    public void enrollFace(String email, FaceVerifyRequest request, String ipAddress) {
        User user = getUser(email);
        faceRecognitionService.enroll(user, request.embeddingBase64());
        auditLogService.record(
                "FACE_ENROLLED", user, "User", user.getId().toString(),
                ipAddress, null, null, "ENROLLED");
    }

    private AuthResponse createAuthenticatedResponse(User user) {
        user.setLastLoginAt(LocalDateTime.now());
        return authenticatedResponse(user, sessions.open(user, portalClientId(user)));
    }

/**
 * Executes the refresh session operation for Module 1.
 * @param refreshToken the refresh token used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public AuthResponse refreshSession(String refreshToken) {
        String sessionId = requireRefreshSession(refreshToken);
        User user = currentUserAccess.authenticatedUser(jwtService.extractUserId(refreshToken),
                        jwtService.extractOrganizationId(refreshToken), jwtService.extractRole(refreshToken))
                .orElseThrow(this::invalidSession);
        AuthSessionService.Tokens tokens = sessions.rotate(user, portalClientId(user), refreshToken, sessionId);
        if (tokens == null) {
            throw invalidSession();
        }
        return authenticatedResponse(user, tokens);
    }

/**
 * Executes the logout operation for Module 1.
 * @param refreshToken the refresh token used to complete this operation
 */
    @Transactional
    public void logout(String refreshToken) {
        String sessionId = requireRefreshSession(refreshToken);
        sessions.revoke(sessionId, jwtService.extractOrganizationId(refreshToken), jwtService.extractUserId(refreshToken));
    }

    private String requireRefreshSession(String token) {
        try {
            if (token != null && jwtService.isRefreshToken(token)) {
                String sessionId = jwtService.extractSessionId(token);
                if (sessionId != null) {
                    return sessionId;
                }
            }
        } catch (JwtException | IllegalArgumentException exception) {
            throw invalidSession();
        }
        throw invalidSession();
    }

    private ResponseStatusException invalidSession() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expired. Sign in again.");
    }

    private Long portalClientId(User user) {
        return user.getRole() == RoleType.CLIENT
                ? clientRepository.findByPortalUserIdAndOrganizationId(user.getId(), user.getOrganization().getId())
                        .map(Client::getId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.FORBIDDEN, "Client portal account is not linked to a client record"))
                : null;
    }

    private AuthResponse authenticatedResponse(User user, AuthSessionService.Tokens tokens) {
        return new AuthResponse(
                AuthResponse.Status.SUCCESS,
                tokens.access(),
                tokens.refresh(),
                null,
                UserResponse.from(user));
    }

    private void ensureDefaultBranch(Organization organization) {
        if (branchRepository == null) {
            return;
        }
        Branch branch = branchRepository
                .findFirstByOrganizationIdAndDefaultBranchTrue(organization.getId()).orElse(null);
        if (branch == null) {
            branch = Branch.create(organization, "Default Branch", true);
        }
        branch.setOrganization(organization);
        branch.setOrganizationId(organization.getId());
        branch.setName("Default Branch");
        branch.setDefaultBranch(true);
        branch.setIsDefault(true);
        branch.setActive(true);
        branch.setIsActive(true);
        branch.setCode("DEFAULT");
        branch.setTimezone(organization.getTimezone() == null ? "UTC" : organization.getTimezone());
        if (branch.getCreatedAt() == null) {
            branch.setCreatedAt(LocalDateTime.now());
        }
        branchRepository.saveAndFlush(branch);
    }

    private void ensureMembership(Organization organization, User user, RoleType role) {
        if (membershipRepository == null) {
            return;
        }
        Membership membership = membershipRepository
                .findByOrganizationIdAndUserId(organization.getId(), user.getId()).orElse(null);
        if (membership == null) {
            membership = Membership.create(organization, user, role);
        }
        membership.setOrganization(organization);
        membership.setOrganizationId(organization.getId());
        membership.setUser(user);
        membership.setUserId(user.getId());
        membership.setRole(role);
        membership.setAllBranchesAccess(role == RoleType.ADMIN);
        membership.setActive(true);
        membership.setStatus("ACTIVE");
        if (membership.getCreatedAt() == null) {
            membership.setCreatedAt(LocalDateTime.now());
        }
        membershipRepository.saveAndFlush(membership);
    }

    private User saveRegistrationAccount(
            Organization organization,
            String fullName,
            String email,
            String encodedPassword,
            String phone,
            RoleType role) {
        User user = userRepository.findByEmailIgnoreCaseAndRole(email, role)
                .orElseGet(() -> User.create(
                        organization, fullName, email, encodedPassword, phone, role));
        user.setOrganization(organization);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(encodedPassword);
        user.setPhone(phone);
        user.setRole(role);
        user.setStatus(User.UserStatus.ACTIVE);
        user.setEmailVerified(false);
        return userRepository.saveAndFlush(user);
    }

    private void issueRegistrationOtp(String email, List<User> roleAccounts) {
        String otp = emailOtpService.generateOtp();
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(EmailOtpService.OTP_EXPIRY_MINUTES);
        roleAccounts.forEach(account -> {
            account.setOtpCode(otp);
            account.setOtpExpiry(expiry);
        });
        userRepository.saveAllAndFlush(roleAccounts);
        emailOtpService.sendRegistrationOtpEmail(email, otp);
    }

    private ResponseStatusException invalidEmailOtp() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Verification code is invalid or expired");
    }

    private void trustDevice(User user, TrustedDevice device, LoginRequest request, String ipAddress) {
        TrustedDevice trustedDevice = device == null
                ? trustedDeviceRepository.save(TrustedDevice.create(
                        user, request.deviceFingerprint(), request.deviceName(), ipAddress, request.location()))
                : device;
        trustedDevice.setDeviceName(normalize(request.deviceName()));
        trustedDevice.setLastIp(ipAddress);
        trustedDevice.setLastLocation(normalize(request.location()));
        trustedDevice.setLastUsedAt(LocalDateTime.now());
        trustedDevice.setTrusted(true);
    }

    private User getUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private User findPasswordResetUser(PasswordResetRequest request) {
        String email = request.email().trim().toLowerCase();
        RoleType targetRole = request.role() == null ? RoleType.ADMIN : request.role();
        return userRepository.findByEmailIgnoreCaseAndRole(email, targetRole)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Account not found. Please register first."));
    }

    private boolean isPasswordResetOtpValid(User user, String otp) {
        return user.getOtpCode() != null
                && user.getOtpExpiry() != null
                && user.getOtpExpiry().isAfter(LocalDateTime.now())
                && user.getOtpCode().equals(otp);
    }

    private ResponseStatusException invalidPasswordResetRequest() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reset request is invalid or expired");
    }

    private String roleLabel(RoleType role) {
        return switch (role) {
            case ADMIN -> "Admin";
            case CLIENT -> "Client";
            case MANAGER -> "Manager";
        };
    }

    private void require(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record Challenge(
            Long userId,
            Long attemptId,
            String deviceFingerprint,
            String deviceName,
            String location,
            String ipAddress,
            LocalDateTime expiresAt) {
    }
}
