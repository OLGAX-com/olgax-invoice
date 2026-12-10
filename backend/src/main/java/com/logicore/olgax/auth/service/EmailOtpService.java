package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class EmailOtpService {

    static final int OTP_EXPIRY_MINUTES = 10;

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
        sendOtpEmail(user.getEmail(), otp);
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
    }

    public String generateOtp() {
        return Integer.toString(secureRandom.nextInt(100_000, 1_000_000));
    }

    public void sendOtpEmail(String email, String otp) {
        if (otp == null || !otp.matches("[0-9]{6}")) {
            throw new IllegalArgumentException("A six-digit numeric verification code is required");
        }
        String username = mailUsername == null ? "" : mailUsername.trim();
        String password = mailPassword == null ? "" : mailPassword.trim().replaceAll("\\s+", "");
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Gmail SMTP credentials must be configured to send one-time codes");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(username);
        message.setTo(email);
        message.setSubject("Olgax Invoice - Your Verification OTP");
        message.setText("Your Olgax Invoice verification code is " + otp
                + ". It expires in " + OTP_EXPIRY_MINUTES + " minutes.");
        mailSender.send(message);
    }
}
