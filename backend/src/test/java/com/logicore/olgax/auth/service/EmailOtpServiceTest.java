package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
        verify(mailSender, org.mockito.Mockito.never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendsMailUsingConfiguredGmailSmtpAndStoresAnExpiringOtp() {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "abc def");
        User user = createUser();
        LocalDateTime beforeIssue = LocalDateTime.now();

        service.issueOtp(user);

        assertNotNull(user.getOtpCode());
        assertTrue(user.getOtpCode().matches("\\d{6}"));
        assertFalse(user.getOtpExpiry().isBefore(beforeIssue.plusMinutes(10)));
        assertFalse(user.getOtpExpiry().isAfter(LocalDateTime.now().plusMinutes(10)));
        var message = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertEquals("admin@example.test", message.getValue().getFrom());
        assertEquals(user.getEmail(), message.getValue().getTo()[0]);
        assertEquals("Olgax Invoice - Your Email Verification OTP", message.getValue().getSubject());
        assertTrue(message.getValue().getText().contains(user.getOtpCode()));
    }

    @Test
    void doesNotStoreOrExposeOtpWhenSmtpDeliveryFails() {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "test-password");
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));
        User user = createUser();

        assertThrows(MailSendException.class, () -> service.issueOtp(user));

        assertNull(user.getOtpCode());
        assertNull(user.getOtpExpiry());
    }

    @Test
    void issuesHashedPasswordResetOtpWithTenMinuteExpiry() {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "test-password");
        User user = createUser();
        LocalDateTime beforeIssue = LocalDateTime.now();

        service.issuePasswordResetOtp(user);

        var message = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        String text = message.getValue().getText();
        String otp = text.replaceAll("(?s).* is ([0-9]{6})\\. It expires.*", "$1");
        assertTrue(otp.matches("\\d{6}"));
        assertNotEquals(otp, user.getResetTokenHash());
        assertTrue(service.matchesPasswordResetOtp(user, otp));
        assertFalse(service.matchesPasswordResetOtp(user, "000000"));
        assertFalse(user.getResetTokenExpiry().isBefore(beforeIssue.plusMinutes(10)));
        assertFalse(user.getResetTokenExpiry().isAfter(LocalDateTime.now().plusMinutes(10)));
        assertEquals("Olgax Invoice - Your Password Reset OTP", message.getValue().getSubject());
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
