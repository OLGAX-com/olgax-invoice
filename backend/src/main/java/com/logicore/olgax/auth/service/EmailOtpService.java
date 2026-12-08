package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class EmailOtpService {

    private static final Logger logger = LoggerFactory.getLogger(EmailOtpService.class);
    private static final int OTP_EXPIRY_MINUTES = 10;

    private final JavaMailSender mailSender;
    private final String mailUsername;
    private final String mailPassword;
    private final boolean devMode;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailOtpService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword,
            @Value("${app.otp.dev-mode:true}") boolean devMode) {
        this.mailSender = mailSender;
        this.mailUsername = mailUsername;
        this.mailPassword = mailPassword;
        this.devMode = devMode;
    }

    public String issueOtp(User user) {
        String otp = Integer.toString(secureRandom.nextInt(100_000, 1_000_000));
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));

        logger.info("[OTP GENERATED] Email: {} | OTP: {}", user.getEmail(), otp);
        String username = mailUsername == null ? "" : mailUsername.trim();
        String password = mailPassword == null ? "" : mailPassword.trim().replaceAll("\\s+", "");
        if (username.isBlank() || password.isBlank()) {
            logger.warn("[OTP EMAIL SKIPPED] SMTP credentials not configured in .env");
            return devMode ? otp : null;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(username);
            message.setTo(user.getEmail());
            message.setSubject("Olgax Invoice - Your Email Verification OTP");
            message.setText("Your Olgax Invoice email verification code is " + otp
                    + ". It expires in " + OTP_EXPIRY_MINUTES + " minutes.");
            mailSender.send(message);
            logger.info("[OTP EMAIL SENT] Successfully delivered to {}", user.getEmail());
            return null;
        } catch (Exception exception) {
            logger.error("[OTP EMAIL FAILED] Reason: {}", exception.getMessage());
            return devMode ? otp : null;
        }
    }
}
