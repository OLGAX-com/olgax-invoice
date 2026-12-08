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
    private final String smtpHost;
    private final boolean devMode;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailOtpService(
            JavaMailSender mailSender,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${app.otp.dev-mode:true}") boolean devMode) {
        this.mailSender = mailSender;
        this.smtpHost = smtpHost;
        this.devMode = devMode;
    }

    public String issueOtp(User user) {
        String otp = Integer.toString(secureRandom.nextInt(100_000, 1_000_000));
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));

        logger.info("[DEV OTP] Email: {} | OTP: {}", user.getEmail(), otp);
        if (smtpHost != null && !smtpHost.isBlank()) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo(user.getEmail());
                message.setSubject("Olgax Invoice email verification");
                message.setText("Your Olgax Invoice verification code is " + otp
                        + ". It expires in " + OTP_EXPIRY_MINUTES + " minutes.");
                mailSender.send(message);
                return null;
            } catch (RuntimeException exception) {
                logger.warn("Unable to send email verification code to {}; using development fallback",
                        user.getEmail(), exception);
            }
        }

        return devMode ? otp : null;
    }
}
