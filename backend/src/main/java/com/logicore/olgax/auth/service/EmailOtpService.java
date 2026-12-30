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
 * Module 1 security and domain service for Email Otp Service workflows, including authentication, session, organization, branch, invitation, risk, or audit behavior.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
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
 * Executes the email otp service operation for Module 1.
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
 * Executes the issue otp operation for Module 1.
 * @param user the user used to complete this operation
 */
    public void issueOtp(User user) {
        String otp = generateOtp();
        sendRegistrationOtpEmail(user.getEmail(), otp);
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
    }

/**
 * Executes the generate otp operation for Module 1.
 * @return the result of the completed Module 1 operation
 */
    public String generateOtp() {
        return Integer.toString(secureRandom.nextInt(100_000, 1_000_000));
    }

/**
 * Executes the send registration otp email operation for Module 1.
 * @param email the email used to complete this operation
 * @param otp the otp used to complete this operation
 */
    public void sendRegistrationOtpEmail(String email, String otp) {
        // Registration codes are restricted to exactly six decimal digits before email delivery.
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
 * Executes the send password reset otp email operation for Module 1.
 * @param email the email used to complete this operation
 * @param otp the otp used to complete this operation
 * @param roleLabel the role label used to complete this operation
 */
    public void sendPasswordResetOtpEmail(String email, String otp, String roleLabel) {
        // Password-reset delivery uses the same six-digit validation format as registration.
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

    public void sendInvitationEmail(String email, String fullName, String invitationUrl) {
        sendHtmlOtpEmail(
                email,
                "",
                "Invitation to the Olgax Client Portal",
                "<p>Hello " + escapeHtml(fullName) + ",</p>"
                        + "<p>You have been invited to the Olgax Client Portal.</p>"
                        + "<p><a href=\"" + escapeHtml(invitationUrl) + "\">Accept invitation</a></p>"
                        + "<p>This invitation expires in 48 hours.</p>");
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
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
