package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDateTime;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailOtpServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    @Test
    void requiresGmailSmtpCredentialsInsteadOfReturningAnOtp() {
        EmailOtpService service = new EmailOtpService(mailSender, "", "");
        User user = createUser();

        assertThrows(IllegalStateException.class, () -> service.issueOtp(user));

        assertNull(user.getOtpCode());
        assertNull(user.getOtpExpiry());
        verify(mailSender, org.mockito.Mockito.never()).send(any(MimeMessage.class));
    }

    @Test
    void sendsMailUsingConfiguredGmailSmtpAndStoresAnExpiringOtp() throws Exception {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "abc def");
        User user = createUser();
        LocalDateTime beforeIssue = LocalDateTime.now();
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        org.mockito.Mockito.when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        service.issueOtp(user);

        assertNotNull(user.getOtpCode());
        assertTrue(user.getOtpCode().matches("\\d{6}"));
        assertFalse(user.getOtpExpiry().isBefore(beforeIssue.plusMinutes(10)));
        assertFalse(user.getOtpExpiry().isAfter(LocalDateTime.now().plusMinutes(10)));
        verify(mailSender).send(mimeMessage);
        assertEquals("Olgax registration verification OTP", mimeMessage.getSubject());
        assertEquals(user.getEmail(), mimeMessage.getAllRecipients()[0].toString());
        assertTrue(mimeMessage.getContent().toString().contains(user.getOtpCode()));
    }

    @Test
    void doesNotStoreOrExposeOtpWhenSmtpDeliveryFails() throws Exception {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "test-password");
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(MimeMessage.class));
        User user = createUser();
        org.mockito.Mockito.when(mailSender.createMimeMessage())
                .thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        assertThrows(MailSendException.class, () -> service.issueOtp(user));

        assertNull(user.getOtpCode());
        assertNull(user.getOtpExpiry());
    }

    @Test
    void registrationOtpUsesTheSharedEmailDeliveryMethod() throws Exception {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "test-password");
        User user = createUser();
        LocalDateTime beforeIssue = LocalDateTime.now();
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        org.mockito.Mockito.when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        service.issueOtp(user);

        verify(mailSender).send(mimeMessage);
        String text = mimeMessage.getContent().toString();
        String otp = text.replaceAll("(?s).*>([0-9]{6})</strong>.*", "$1");
        assertTrue(otp.matches("\\d{6}"));
        assertEquals(otp, user.getOtpCode());
        assertFalse(user.getOtpExpiry().isBefore(beforeIssue.plusMinutes(10)));
        assertFalse(user.getOtpExpiry().isAfter(LocalDateTime.now().plusMinutes(10)));
        assertEquals("Olgax registration verification OTP", mimeMessage.getSubject());
        assertEquals(
                "<p>Olgax registration verification OTP: "
                        + "<strong style=\"font-size: 20px; letter-spacing: 3px;\">"
                        + otp + "</strong></p>",
                text);
    }

    @Test
    void passwordResetEmailUsesTheRoleSpecificHtmlTemplate() throws Exception {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "test-password");
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        org.mockito.Mockito.when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        service.sendPasswordResetOtpEmail("user@example.test", "123456", "Admin");

        verify(mailSender).send(mimeMessage);
        assertEquals("Olgax Admin password reset OTP", mimeMessage.getSubject());
        assertEquals("user@example.test", mimeMessage.getAllRecipients()[0].toString());
        assertEquals(
                "<p>Olgax <strong>Admin</strong> password reset OTP: "
                        + "<strong style=\"font-size: 20px; letter-spacing: 3px;\">123456</strong></p>",
                mimeMessage.getContent());
    }

    private static User createUser() {
        return User.create(
                Organization.create("Olgax", "admin@example.test", null, "USD"),
                "Administrator",
                "admin@example.test",
                "encoded-password",
                null,
                RoleType.ADMIN);
    }
}
