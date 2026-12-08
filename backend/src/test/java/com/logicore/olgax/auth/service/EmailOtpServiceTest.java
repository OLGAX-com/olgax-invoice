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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class EmailOtpServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    @Test
    void createsTenMinuteOtpAndReturnsItOnlyInDevFallback() {
        EmailOtpService service = new EmailOtpService(mailSender, "", "", true);
        User user = createUser();
        LocalDateTime beforeIssue = LocalDateTime.now();

        String devOtp = service.issueOtp(user);

        assertNotNull(devOtp);
        assertTrue(devOtp.matches("\\d{6}"));
        assertEquals(devOtp, user.getOtpCode());
        assertFalse(user.getOtpExpiry().isBefore(beforeIssue.plusMinutes(10)));
        assertFalse(user.getOtpExpiry().isAfter(LocalDateTime.now().plusMinutes(10)));
        verifyNoInteractions(mailSender);
    }

    @Test
    void sendsMailAndDoesNotReturnOtpWhenSmtpIsConfigured() {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "abc def", true);
        User user = createUser();

        String devOtp = service.issueOtp(user);

        assertNull(devOtp);
        var message = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertEquals("admin@example.test", message.getValue().getFrom());
        assertEquals(user.getEmail(), message.getValue().getTo()[0]);
        assertEquals("Olgax Invoice - Your Email Verification OTP", message.getValue().getSubject());
        assertTrue(message.getValue().getText().contains(user.getOtpCode()));
    }

    @Test
    void doesNotReturnOtpWhenDevModeIsDisabled() {
        EmailOtpService service = new EmailOtpService(mailSender, "", "", false);

        assertNull(service.issueOtp(createUser()));
        verifyNoInteractions(mailSender);
    }

    @Test
    void fallsBackToDevOtpWhenSmtpDeliveryFails() {
        EmailOtpService service = new EmailOtpService(mailSender, "admin@example.test", "test-password", true);
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        String devOtp = service.issueOtp(createUser());

        assertNotNull(devOtp);
        assertTrue(devOtp.matches("\\d{6}"));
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
