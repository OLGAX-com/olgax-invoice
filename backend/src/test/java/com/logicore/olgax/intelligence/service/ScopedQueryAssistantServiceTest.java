package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.payment.entity.Payment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpStatus;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

@ExtendWith(MockitoExtension.class)
class ScopedQueryAssistantServiceTest {

    @Mock
    private ClientPortalService portalService;

    @Mock
    private Client client;

    @Mock
    private Invoice invoice;

    @Mock
    private Organization organization;

    private ScopedQueryAssistantService service;

    @BeforeEach
    void setUp() {
        service = new ScopedQueryAssistantService(
                portalService, RestClient.builder(), "", "", "", "test-model", "test-model");
    }

    @Test
    void rejectsOrganizationExpensesAndOtherClientRequestsBeforeLoadingPortalData() {
        var response = service.answer("client@example.test", "Show payroll expenses for another client");

        assertTrue(response.outOfScope());
        assertTrue(response.answer().contains("your own invoices"));
        assertTrue(response.referencedInvoices().isEmpty());
        verifyNoInteractions(portalService);
    }

    @Test
    void rejectsNamedThirdPartyQuestionsBeforeLoadingFinancialContext() {
        when(portalService.resolveClient("client@example.test")).thenReturn(client);
        when(client.getName()).thenReturn("Example Corp");

        var response = service.answer("client@example.test", "Does Acme owe money?");

        assertTrue(response.outOfScope());
        assertTrue(response.referencedInvoices().isEmpty());
        verify(portalService).resolveClient("client@example.test");
        verify(portalService, never()).ownInvoices(client);
        verify(portalService, never()).ownPayments(client);
    }

    @Test
    void offlineAnswerUsesOnlyTheAuthenticatedClientsInvoiceBalance() {
        when(portalService.resolveClient("client@example.test")).thenReturn(client);
        when(portalService.ownInvoices(client)).thenReturn(List.of(invoice));
        when(portalService.ownPayments(client)).thenReturn(List.<Payment>of());
        when(client.getName()).thenReturn("Example Corp");
        when(client.getOrganization()).thenReturn(organization);
        when(organization.getCurrency()).thenReturn("USD");
        when(invoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);
        when(invoice.getGrandTotal()).thenReturn(new BigDecimal("125.00"));
        when(invoice.getAmountPaid()).thenReturn(new BigDecimal("25.00"));
        when(invoice.getDueDate()).thenReturn(LocalDate.now().plusDays(5));
        when(invoice.getId()).thenReturn(21L);
        when(invoice.getInvoiceNumber()).thenReturn("INV-21");

        var response = service.answer("client@example.test", "What is my outstanding balance?");

        assertFalse(response.outOfScope());
        assertEquals("Your outstanding invoice balance is 100.00 USD.", response.answer());
        assertEquals(21L, response.referencedInvoices().get(0).id());
        verify(portalService).ownInvoices(client);
        verify(portalService).ownPayments(client);
    }

    @Test
    void fallsBackToOfflineAnswerWhenGeminiRequestFails() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(
                        "https://generativelanguage.googleapis.com/v1beta/models/test-model:generateContent?key=test-key"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        service = new ScopedQueryAssistantService(
                portalService, builder, "test-key", "", "", "test-model", "test-model");
        when(portalService.resolveClient("client@example.test")).thenReturn(client);
        when(portalService.ownInvoices(client)).thenReturn(List.of(invoice));
        when(portalService.ownPayments(client)).thenReturn(List.<Payment>of());
        when(client.getName()).thenReturn("Example Corp");
        when(client.getOrganization()).thenReturn(organization);
        when(organization.getCurrency()).thenReturn("USD");
        when(invoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);
        when(invoice.getGrandTotal()).thenReturn(new BigDecimal("125.00"));
        when(invoice.getAmountPaid()).thenReturn(new BigDecimal("25.00"));
        when(invoice.getDueDate()).thenReturn(LocalDate.now().plusDays(5));
        when(invoice.getId()).thenReturn(21L);
        when(invoice.getInvoiceNumber()).thenReturn("INV-21");

        var response = service.answer("client@example.test", "What is my outstanding balance?");

        assertEquals("Your outstanding invoice balance is 100.00 USD.", response.answer());
        assertFalse(response.outOfScope());
        server.verify();
    }
}
