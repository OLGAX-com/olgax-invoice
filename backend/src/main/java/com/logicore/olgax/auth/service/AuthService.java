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
import com.logicore.olgax.auth.entity.LoginAttempt;
import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.TrustedDevice;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.LoginAttemptRepository;
import com.logicore.olgax.auth.repository.OrganizationRepository;
import com.logicore.olgax.auth.repository.TrustedDeviceRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.config.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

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
    private final String dummyPasswordHash;
    private final Map<String, Challenge> challenges = new ConcurrentHashMap<>();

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
            EmailOtpService emailOtpService) {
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
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        User existingUser = userRepository.findByEmailIgnoreCaseAndRole(email, RoleType.ADMIN).orElse(null);
        if (existingUser != null && existingUser.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        if (existingUser == null
                && (userRepository.existsByEmailIgnoreCaseAndRole(email, RoleType.STAFF)
                || userRepository.existsByEmailIgnoreCaseAndRole(email, RoleType.CLIENT))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        if (existingUser != null) {
            emailOtpService.issueOtp(existingUser);
            return new RegistrationResponse(
                    "OTP_REQUIRED",
                    email,
                    "A new verification code has been sent to your email address.");
        }
        Organization organization = organizationRepository.save(Organization.create(
                request.organizationName().trim(),
                email,
                normalize(request.phone()),
                normalize(request.currency())));
        String passwordHash = passwordEncoder.encode(request.password());
        User user = userRepository.save(User.create(
                organization,
                request.fullName().trim(),
                email,
                passwordHash,
                normalize(request.phone()),
                RoleType.ADMIN));
        user.setEmailVerified(false);
        userRepository.save(User.create(
                organization,
                request.fullName().trim() + " (Staff)",
                email,
                passwordHash,
                normalize(request.phone()),
                RoleType.STAFF));
        User clientUser = userRepository.save(User.create(
                organization,
                request.fullName().trim() + " (Client)",
                email,
                passwordHash,
                normalize(request.phone()),
                RoleType.CLIENT));
        Client portalClient = Client.create(
                organization,
                request.fullName().trim(),
                email,
                normalize(request.phone()),
                null,
                null);
        portalClient.setPortalUser(clientUser);
        clientRepository.save(portalClient);
        emailOtpService.issueOtp(user);
        auditLogService.record(
                "REGISTER", user, "Organization", organization.getId().toString(),
                null, null, null, "SUCCESS");
        return new RegistrationResponse(
                "OTP_REQUIRED",
                email,
                "A verification code has been sent to your email address.");
    }

    @Transactional
    public AuthResponse verifyEmailOtp(VerifyEmailOtpRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCaseAndRole(email, RoleType.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Verification code is invalid or expired"));
        LocalDateTime now = LocalDateTime.now();
        if (user.isEmailVerified()
                || user.getOtpCode() == null
                || user.getOtpExpiry() == null
                || !user.getOtpExpiry().isAfter(now)
                || !user.getOtpCode().equals(request.otp())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Verification code is invalid or expired");
        }

        List<User> roleAccounts = userRepository.findAllByEmailIgnoreCase(email).stream()
                .filter(account -> account.getRole() == RoleType.ADMIN
                        || account.getRole() == RoleType.STAFF
                        || account.getRole() == RoleType.CLIENT)
                .toList();
        roleAccounts.forEach(account -> {
            account.setEmailVerified(true);
            account.setOtpCode(null);
            account.setOtpExpiry(null);
        });
        userRepository.saveAll(roleAccounts);
        auditLogService.record(
                "EMAIL_VERIFIED", user, "User", user.getId().toString(),
                null, null, null, "SUCCESS");
        return createAuthenticatedResponse(user);
    }

    @Transactional
    public RegistrationResponse resendOtp(ResendOtpRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCaseAndRole(email, RoleType.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No account exists with this email address"));
        if (user.isEmailVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "This email address has already been verified");
        }

        emailOtpService.issueOtp(user);
        return new RegistrationResponse(
                "OTP_REQUIRED",
                email,
                "A new verification code has been sent to your email address.");
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCaseAndRole(email, request.role()).orElse(null);
        boolean passwordMatches = user == null
                ? passwordEncoder.matches(request.password(), dummyPasswordHash)
                : passwordEncoder.matches(request.password(), user.getPassword());
        if (user == null || !passwordMatches) {
            loginAttemptRepository.save(LoginAttempt.create(
                    user, email, ipAddress, request.location(), 0, LoginAttempt.RiskLevel.LOW,
                    false, "FAILED"));
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
        }
        if (!user.isEmailVerified()) {
            loginAttemptRepository.save(LoginAttempt.create(
                    user, email, ipAddress, request.location(), 0, LoginAttempt.RiskLevel.LOW,
                    false, "EMAIL_UNVERIFIED"));
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please verify your email address with the OTP sent to your inbox before logging in.");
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

    @Transactional
    public void forgotPassword(PasswordResetRequest request) {
        require(request.email(), "Email is required");
        require(request.role() == null ? null : request.role().name(), "Account role is required");
        userRepository.findByEmailIgnoreCaseAndRole(request.email().trim(), request.role())
                .ifPresent(user -> {
                    String otp = emailOtpService.generateOtp();
                    emailOtpService.sendOtpEmail(user.getEmail(), otp);
                    user.setOtpCode(otp);
                    user.setOtpExpiry(LocalDateTime.now().plusMinutes(EmailOtpService.OTP_EXPIRY_MINUTES));
                    user.setResetTokenHash(null);
                    user.setResetTokenExpiry(null);
                    userRepository.save(user);
                });
    }

    @Transactional(readOnly = true)
    public void verifyPasswordResetOtp(PasswordResetRequest request) {
        require(request.email(), "Email is required");
        require(request.role() == null ? null : request.role().name(), "Account role is required");
        require(request.otp(), "Verification code is required");
        User user = findPasswordResetUser(request);
        if (!isPasswordResetOtpValid(user, request.otp())) {
            throw invalidPasswordResetRequest();
        }
    }

    @Transactional
    public void resetPassword(PasswordResetRequest request) {
        require(request.email(), "Email is required");
        require(request.role() == null ? null : request.role().name(), "Account role is required");
        require(request.otp(), "Verification code is required");
        require(request.newPassword(), "New password is required");
        User user = findPasswordResetUser(request);
        if (!isPasswordResetOtpValid(user, request.otp())) {
            throw invalidPasswordResetRequest();
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setOtpCode(null);
        user.setOtpExpiry(null);
        user.setResetTokenHash(null);
        user.setResetTokenExpiry(null);
        auditLogService.record(
                "PASSWORD_RESET", user, "User", user.getId().toString(),
                null, null, null, "PASSED");
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        User user = getUser(email);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    }

    @Transactional
    public UserResponse updateProfile(String email, UserProfileUpdateRequest request) {
        User user = getUser(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(normalize(request.phone()));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(String email) {
        return UserResponse.from(getUser(email));
    }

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
        Long clientId = user.getRole() == RoleType.CLIENT
                ? clientRepository.findByPortalUserId(user.getId())
                        .map(Client::getId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.FORBIDDEN, "Client portal account is not linked to a client record"))
                : null;
        return new AuthResponse(
                AuthResponse.Status.SUCCESS,
                jwtService.generateToken(user, clientId),
                jwtService.generateRefreshToken(user, clientId),
                null,
                UserResponse.from(user));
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
        return userRepository.findByEmailIgnoreCaseAndRole(request.email().trim(), request.role())
                .orElseThrow(this::invalidPasswordResetRequest);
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
