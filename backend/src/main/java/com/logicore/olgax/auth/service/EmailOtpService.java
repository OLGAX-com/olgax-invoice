package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.User;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;

/**
 * Provides the email otp service service for the Auth module.
 *
 * @author Olgax development team
 */
@Service
public class EmailOtpService {

    static final int OTP_EXPIRY_MINUTES = 10;

    private final JavaMailSender mailSender;
    private final String mailUsername;
    private final String mailPassword;
    private final SecureRandom secureRandom = new SecureRandom();

/**
 * Executes the email otp service operation for this service.
 */
    public EmailOtpService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword) {
        this.mailSender = mailSender;
        this.mailUsername = mailUsername;
        this.mailPassword = mailPassword;
    }

/**
 * Executes the issue otp operation for this service.
 * @param user input supplied for the operation
 */
    public void issueOtp(User user) {
        String otp = generateOtp();
        sendRegistrationOtpEmail(user.getEmail(), otp);
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
    }

/**
 * Executes the generate otp operation for this service.
 * @return the operation result
 */
    public String generateOtp() {
        return Integer.toString(secureRandom.nextInt(100_000, 1_000_000));
    }

/**
 * Executes the send registration otp email operation for this service.
 * @param email input supplied for the operation
 * @param otp input supplied for the operation
 */
    public void sendRegistrationOtpEmail(String email, String otp) {
        if (otp == null || !otp.matches("[0-9]{6}")) {
            throw new IllegalArgumentException("A six-digit numeric verification code is required");
        }
        sendHtmlOtpEmail(
                email,
                otp,
                "Olgax registration verification OTP",
                "<p>Olgax registration verification OTP: "
                        + "<strong style=\"font-size: 20px; letter-spacing: 3px;\">"
                        + otp + "</strong></p>");
    }

/**
 * Executes the send password reset otp email operation for this service.
 * @param email input supplied for the operation
 * @param otp input supplied for the operation
 * @param roleLabel input supplied for the operation
 */
    public void sendPasswordResetOtpEmail(String email, String otp, String roleLabel) {
        if (otp == null || !otp.matches("[0-9]{6}")) {
            throw new IllegalArgumentException("A six-digit numeric verification code is required");
        }
        sendHtmlOtpEmail(
                email,
                otp,
                "Olgax " + roleLabel + " password reset OTP",
                "<p>Olgax <strong>" + roleLabel
                        + "</strong> password reset OTP: "
                        + "<strong style=\"font-size: 20px; letter-spacing: 3px;\">"
                        + otp + "</strong></p>");
    }

    private void sendHtmlOtpEmail(String email, String otp, String subject, String htmlBody) {
        String username = mailUsername == null ? "" : mailUsername.trim();
        String password = mailPassword == null ? "" : mailPassword.trim().replaceAll("\\s+", "");
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Gmail SMTP credentials must be configured to send one-time codes");
        }
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(username);
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
        } catch (MessagingException exception) {
            throw new MailPreparationException("Could not prepare OTP email", exception);
        }
        mailSender.send(message);
    }
}
