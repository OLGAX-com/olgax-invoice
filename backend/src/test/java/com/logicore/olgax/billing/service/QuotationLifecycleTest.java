package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.dto.InvoiceResponse;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.repository.QuotationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuotationLifecycleTest {
    @Test
    void requiresAcceptanceBeforeConversionAndRecordsItsEvidence() {
        var users = mock(UserRepository.class);
        var quotations = mock(QuotationRepository.class);
        var invoiceService = mock(InvoiceService.class);
        var invoices = mock(InvoiceRepository.class);
        var service = new QuotationService(users, quotations, invoices,
                mock(BillingCalculationService.class), invoiceService, mock(InvoicePdfService.class),
                mock(AuditLogService.class));
        var organization = Organization.create("Issuer", "owner@example.test", null, "USD");
        ReflectionTestUtils.setField(organization, "id", 1L);
        var user = User.create(organization, "Owner", "owner@example.test", "hash", null, RoleType.ADMIN);
        ReflectionTestUtils.setField(user, "id", 4L);
        var client = Client.create(organization, "Client", null, null, null, null);
        var quote = Quotation.create(organization, client, "QUO-TEST", LocalDate.now(), LocalDate.now().plusDays(10));
        quote.setId(9L);
        when(users.findByEmailIgnoreCase(user.getEmail())).thenReturn(Optional.of(user));
        when(quotations.lockByIdAndOrganizationId(9L, 1L)).thenReturn(Optional.of(quote));

        assertThatThrownBy(() -> service.convertToInvoice(user.getEmail(), 9L, true, null))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("Only accepted");
        verifyNoInteractions(invoiceService);
        service.transition(user.getEmail(), 9L, Quotation.QuotationStatus.SENT, null, null);
        assertThatThrownBy(() -> service.transition(user.getEmail(), 9L, Quotation.QuotationStatus.ACCEPTED, " ", null))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("accepted");
        service.transition(user.getEmail(), 9L, Quotation.QuotationStatus.ACCEPTED, "Approval from client by email", null);
        assertThat(quote.getAcceptedByUserId()).isEqualTo(4L);
        assertThat(quote.getAcceptanceEvidence()).isEqualTo("Approval from client by email");
        assertThat(quote.getAcceptedAt()).isNotNull();

        var response = mock(InvoiceResponse.class);
        when(response.id()).thenReturn(33L);
        when(invoiceService.createFromQuotation(user.getEmail(), quote, true, null)).thenReturn(response);
        assertThat(service.convertToInvoice(user.getEmail(), 9L, true, null)).isSameAs(response);
        var invoice = Invoice.create(organization, client, "INV-TEST", LocalDate.now(), LocalDate.now().plusDays(10));
        when(invoices.findByQuotationIdAndOrganizationId(9L, 1L)).thenReturn(Optional.of(invoice));
        when(invoiceService.response(invoice, false, null)).thenReturn(response);
        assertThat(service.convertToInvoice(user.getEmail(), 9L, true, null)).isSameAs(response);
        verify(invoiceService).createFromQuotation(user.getEmail(), quote, true, null);
    }
}
