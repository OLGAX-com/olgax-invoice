package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InvoiceLifecycleTest {
    private final UserRepository users = mock(UserRepository.class);
    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final InvoicePdfService pdfs = mock(InvoicePdfService.class);
    private final InvoiceDeliveryService deliveries = mock(InvoiceDeliveryService.class);
    private final InvoiceService service = new InvoiceService(users, invoices,
            mock(BillingCalculationService.class), mock(DuplicateDetector.class),
            pdfs, deliveries, mock(AuditLogService.class), 30);

    private final Organization organization = Organization.create("Original issuer", "owner@example.test", null, "USD");
    private final Client client = Client.create(organization, "Original client", "client@example.test", null, null, null);
    private final Invoice invoice = Invoice.create(organization, client, "INV-TEST",
            LocalDate.now(), LocalDate.now().plusDays(30));

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(organization, "id", 1L);
        ReflectionTestUtils.setField(invoice, "id", 2L);
        User actor = User.create(organization, "Owner", "owner@example.test", "hash", null, RoleType.ADMIN);
        when(users.findByEmailIgnoreCase(actor.getEmail())).thenReturn(Optional.of(actor));
        when(invoices.findForPaymentByIdAndOrganizationId(2L, 1L)).thenReturn(Optional.of(invoice));
        when(invoices.findByIdAndOrganizationId(2L, 1L)).thenReturn(Optional.of(invoice));
        invoice.setGrandTotal(new BigDecimal("100.00"));
    }

    @Test
    void issueFreezesBillingDetailsAndResendingPreservesTheBalance() throws Exception {
        service.issue("owner@example.test", 2L, null);
        organization.setName("Updated issuer");
        organization.setCurrency("EUR");
        client.setName("Updated client");
        service.issue("owner@example.test", 2L, null);
        assertThat(invoice.documentDetails().getIssuerName()).isEqualTo("Original issuer");
        assertThat(invoice.documentDetails().getBilledName()).isEqualTo("Original client");
        invoice.setAmountPaid(new BigDecimal("40.00"));
        invoice.setStatus(Invoice.InvoiceStatus.PARTIALLY_PAID);
        invoice.setDueDate(LocalDate.now().minusDays(2));

        var message = new MimeMessage(Session.getInstance(new Properties()));
        when(mail.createMimeMessage()).thenReturn(message);
        when(pdfs.generate(invoice)).thenReturn(new byte[]{1});
        var response = service.send("owner@example.test", 2L, null);
        verify(deliveries).queue(invoice, "client@example.test");
        assertThat(response.status()).isEqualTo(Invoice.InvoiceStatus.PARTIALLY_PAID);
        assertThat(response.overdue()).isTrue();
        assertThat(response.amountDue()).isEqualByComparingTo("60.00");
        var email = new InvoiceDeliveryService(null, null, invoices, pdfs, mail)
                .message(invoice, "client@example.test");
        var mixed = (MimeMultipart) email.getContent();
        var related = (MimeMultipart) mixed.getBodyPart(0).getContent();
        assertThat(related.getBodyPart(0).getContent().toString()).contains("60.00 USD");
    }

    @Test
    void rejectsVoidingAnInvoiceWithAllocatedPayments() {
        invoice.setAmountPaid(new BigDecimal("40.00"));
        invoice.setStatus(Invoice.InvoiceStatus.PARTIALLY_PAID);
        assertThatThrownBy(() -> service.cancel("owner@example.test", 2L, "Correction", null))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("allocated payments");
    }
}
