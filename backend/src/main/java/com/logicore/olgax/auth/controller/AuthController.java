package com.logicore.olgax.auth.controller;

import com.logicore.olgax.auth.dto.AuthResponse;
import com.logicore.olgax.auth.dto.ChangePasswordRequest;
import com.logicore.olgax.auth.dto.FaceVerifyRequest;
import com.logicore.olgax.auth.dto.LoginRequest;
import com.logicore.olgax.auth.dto.PasswordResetRequest;
import com.logicore.olgax.auth.dto.RegistrationResponse;
import com.logicore.olgax.auth.dto.ResendOtpRequest;
import com.logicore.olgax.auth.dto.RegisterRequest;
import com.logicore.olgax.auth.dto.RegisterClientRequest;
import com.logicore.olgax.auth.dto.UserProfileUpdateRequest;
import com.logicore.olgax.auth.dto.UserResponse;
import com.logicore.olgax.auth.dto.VerifyEmailOtpRequest;
import com.logicore.olgax.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * HTTP entry point for Auth Controller; exposes protected Module 1 workflows and enforces the authentication or authorization boundary.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public RegistrationResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/register-client")
    public RegistrationResponse registerClient(@Valid @RequestBody RegisterClientRequest request) {
        return authService.registerClient(request);
    }

    @PostMapping("/verify-email-otp")
    public AuthResponse verifyEmailOtp(@Valid @RequestBody VerifyEmailOtpRequest request) {
        return authService.verifyEmailOtp(request);
    }

    @PostMapping("/resend-otp")
    public RegistrationResponse resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        return authService.resendOtp(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        return authService.login(request, servletRequest.getRemoteAddr());
    }

    @PostMapping("/verify-face")
    public AuthResponse verifyFace(@Valid @RequestBody FaceVerifyRequest request) {
        return authService.verifyFace(request);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody PasswordResetRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(Map.of(
                "message", "If the account exists, password reset instructions have been sent."));
    }

    @PostMapping("/verify-reset-otp")
    public ResponseEntity<Map<String, Object>> verifyResetOtp(
            @Valid @RequestBody PasswordResetRequest request) {
        authService.verifyPasswordResetOtp(request);
        return ResponseEntity.ok(Map.of(
                "valid", true,
                "message", "OTP verified. You may now set a new password."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(Map.of("message", "Your password has been updated."));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(
            Authentication authentication, @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(authentication.getName(), request);
        return ResponseEntity.ok(Map.of("message", "Your password has been updated."));
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@RequestBody Map<String, String> request) {
        return authService.refreshSession(request.get("refreshToken"));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody Map<String, String> request) {
        authService.logout(request.get("refreshToken"));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/enroll-face")
    public ResponseEntity<Map<String, String>> enrollFace(
            Authentication authentication,
            @Valid @RequestBody FaceVerifyRequest request,
            HttpServletRequest servletRequest) {
        authService.enrollFace(authentication.getName(), request, servletRequest.getRemoteAddr());
        return ResponseEntity.ok(Map.of("message", "Face template enrolled."));
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return authService.currentUser(authentication.getName());
    }

    @PutMapping({"/me", "/profile"})
    public UserResponse updateProfile(
            Authentication authentication, @Valid @RequestBody UserProfileUpdateRequest request) {
        return authService.updateProfile(authentication.getName(), request);
    }
}
