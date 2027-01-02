package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.User;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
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
    private static final String GMAIL_HOST = "smtp.gmail.com";
    private static final String CREDENTIAL_ERROR =
            "Email delivery is unavailable. Check SPRING_MAIL_USERNAME (full email address) "
                    + "and SPRING_MAIL_PASSWORD (Google App Password).";
    private final boolean missingPassword;
    private final JavaMailSender fallback;
    private final SecureRandom secureRandom = new SecureRandom();

/**
 * Executes the email otp service operation for Module 1.
 */
    public EmailOtpService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword) {
        this.mailUsername = mailUsername == null ? "" : mailUsername.trim();
        String password = mailPassword == null ? "" : mailPassword.replaceAll("\\s+", "");
        this.missingPassword = password.isBlank();
        if (mailSender instanceof JavaMailSenderImpl smtp && isGmail(smtp.getHost())) {
            int port = smtp.getPort() == -1 ? 587 : smtp.getPort();
            this.mailSender = gmailSender(smtp, password, port);
            this.fallback = port == 587 ? gmailSender(smtp, password, 465) : null;
        } else {
            this.mailSender = mailSender;
            this.fallback = null;
        }
    }

    private static boolean isGmail(String host) {
        if (host == null) return false;
        String name = host.trim().toLowerCase(Locale.ROOT).replaceFirst("^https?://", "")
                .replaceFirst("/+$", "");
        return name.equals("gmail.com") || name.equals(GMAIL_HOST);
    }

    private JavaMailSenderImpl gmailSender(JavaMailSenderImpl source, String password, int port) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(GMAIL_HOST);
        sender.setPort(port);
        sender.setUsername(mailUsername);
        sender.setPassword(password);
        Properties settings = (Properties) source.getJavaMailProperties().clone();
        // Use the JVM certificate authorities and verify the actual SMTP hostname.
        settings.remove("mail.smtp.ssl.trust");
        settings.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        settings.setProperty("mail.smtp.ssl.enable", Boolean.toString(port == 465));
        settings.setProperty("mail.smtp.starttls.enable", Boolean.toString(port != 465));
        settings.setProperty("mail.smtp.starttls.required", Boolean.toString(port != 465));
        sender.setJavaMailProperties(settings);
        return sender;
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
        if (mailUsername.isBlank() || missingPassword) {
            throw new IllegalStateException(CREDENTIAL_ERROR);
        }
        try {
            new InternetAddress(mailUsername, true).validate();
        } catch (AddressException invalid) {
            throw new IllegalStateException(CREDENTIAL_ERROR, invalid);
        }
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(mailUsername);
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
        } catch (MessagingException exception) {
            throw new MailPreparationException("Could not prepare OTP email", exception);
        }
        try {
            deliver(message);
        } catch (MailAuthenticationException rejected) {
            throw new IllegalStateException(CREDENTIAL_ERROR, rejected);
        }
    }

    private void deliver(MimeMessage message) {
        try {
            mailSender.send(message);
        } catch (MailSendException failure) {
            if (fallback == null || !isConnectTimeout(failure)) throw failure;
            fallback.send(message);
        }
    }

    // A read timeout after DATA may mean Gmail already accepted the message.
    static boolean isConnectTimeout(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof ConnectException) {
                String detail = String.valueOf(cause.getMessage()).toLowerCase(Locale.ROOT);
                return detail.contains("connect") && (detail.contains("timed out") || detail.contains("timeout"));
            }
        }
        return false;
    }
}
