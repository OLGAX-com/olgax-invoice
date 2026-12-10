package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
public class EmailOtpService {

    private static final int OTP_EXPIRY_MINUTES = 10;

    private final JavaMailSender mailSender;
    private final String mailUsername;
    private final String mailPassword;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailOtpService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword) {
        this.mailSender = mailSender;
        this.mailUsername = mailUsername;
        this.mailPassword = mailPassword;
    }

    public void issueOtp(User user) {
        String otp = generateOtp();
        sendOtp(user, otp, "Olgax Invoice - Your Email Verification OTP",
                "email verification code");
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
    }

    public void issuePasswordResetOtp(User user) {
        String otp = generateOtp();
        sendOtp(user, otp, "Olgax Invoice - Your Password Reset OTP",
                "password reset verification code");
        user.setResetTokenHash(hash(otp));
        user.setResetTokenExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
    }

    public boolean matchesPasswordResetOtp(User user, String otp) {
        if (user.getResetTokenHash() == null || otp == null) {
            return false;
        }
        return MessageDigest.isEqual(
                user.getResetTokenHash().getBytes(StandardCharsets.UTF_8),
                hash(otp).getBytes(StandardCharsets.UTF_8));
    }

    private String generateOtp() {
        return Integer.toString(secureRandom.nextInt(100_000, 1_000_000));
    }

    private void sendOtp(User user, String otp, String subject, String purpose) {
        String username = mailUsername == null ? "" : mailUsername.trim();
        String password = mailPassword == null ? "" : mailPassword.trim().replaceAll("\\s+", "");
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Gmail SMTP credentials must be configured to send one-time codes");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(username);
        message.setTo(user.getEmail());
        message.setSubject(subject);
        message.setText("Your Olgax Invoice " + purpose + " is " + otp
                + ". It expires in " + OTP_EXPIRY_MINUTES + " minutes.");
        mailSender.send(message);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required to hash reset codes", exception);
        }
    }
}
