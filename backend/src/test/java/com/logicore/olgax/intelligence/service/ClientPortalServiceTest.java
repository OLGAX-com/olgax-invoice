package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.InvoiceIssueSnapshot;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.service.InvoicePdfService;
import com.logicore.olgax.billing.repository.QuotationRepository;
import com.logicore.olgax.intelligence.repository.NotificationAlertRepository;
import com.logicore.olgax.payment.repository.PaymentRepository;
import com.logicore.olgax.payment.service.PaymentService;
import jakarta.persistence.EntityManager;
import org.hibernate.Filter;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClientPortalServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private QuotationRepository quotationRepository;

    @Mock
    private NotificationAlertRepository notificationAlertRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private InvoicePdfService invoicePdfService;

    @Mock
    private PaymentService paymentService;

    @Mock
    private User actor;

    @Mock
    private Organization organization;

    @Mock
    private Client client;

    @Mock
    private Invoice invoice;

    private ClientPortalService service;

    @BeforeEach
    void setUp() {
        service = new ClientPortalService(
                userRepository, clientRepository, invoiceRepository, paymentRepository, invoicePdfService, paymentService);
        org.mockito.Mockito.lenient()
                .when(userRepository.findByEmailIgnoreCase("client@example.test")).thenReturn(Optional.of(actor));
        when(actor.getRole()).thenReturn(RoleType.CLIENT);
        when(actor.getId()).thenReturn(7L);
        org.mockito.Mockito.lenient().when(actor.getEmail()).thenReturn("client@example.test");
        org.mockito.Mockito.lenient().when(clientRepository.findAllByPortalUserId(7L)).thenReturn(java.util.List.of());
        org.mockito.Mockito.lenient().when(clientRepository.findAllByEmailIgnoreCase("client@example.test"))
                .thenReturn(java.util.List.of(client));
        org.mockito.Mockito.lenient().when(client.getOrganization()).thenReturn(organization);
        org.mockito.Mockito.lenient().when(organization.getId()).thenReturn(40L);
        when(client.getId()).thenReturn(90L);
    }

    @Test
    void invoicePdfLookupUsesTheAuthenticatedClientsOrganizationAndClientIds() {
        byte[] pdf = new byte[] { 1, 2, 3 };
        when(invoiceRepository.findByIdAndClientIdIn(501L, java.util.Set.of(90L)))
                .thenReturn(Optional.of(invoice));
        when(invoice.isVisibleInPortal()).thenReturn(true);
        when(invoicePdfService.generate(invoice)).thenReturn(pdf);

        byte[] result = service.invoicePdf("client@example.test", 501L);

        assertArrayEquals(pdf, result);
        verify(invoiceRepository).findByIdAndClientIdIn(501L, java.util.Set.of(90L));
    }

    @Test
    void draftOrUnpublishedPdfIsUnavailableEvenToItsClient() {
        when(invoiceRepository.findByIdAndClientIdIn(501L, java.util.Set.of(90L)))
                .thenReturn(Optional.of(invoice));

        org.junit.jupiter.api.Assertions.assertThrows(com.logicore.olgax.common.exception.ResourceNotFoundException.class,
                () -> service.invoicePdf("client@example.test", 501L));
        org.mockito.Mockito.verifyNoInteractions(invoicePdfService);
    }

    @Test
    void resolvesAndLinksAdditionalClientRecordsByEmail() {
        Client emailMatchedClient = org.mockito.Mockito.mock(Client.class);
        when(clientRepository.findAllByEmailIgnoreCase("client@example.test"))
                .thenReturn(java.util.List.of(client, emailMatchedClient));
        when(emailMatchedClient.getId()).thenReturn(91L);

        var clients = service.resolveClients(actor);

        assertEquals(2, clients.size());
        verify(emailMatchedClient).setPortalUser(actor);
        verify(clientRepository).saveAll(java.util.List.of(client, emailMatchedClient));
    }

    @Test
    void dashboardUsesEmailAndPortalUserMatchesAndReadsAcrossBranchScope() {
        Client emailMatchedClient = org.mockito.Mockito.mock(Client.class);
        Invoice issuedInvoice = org.mockito.Mockito.mock(Invoice.class);
        Invoice draftInvoice = org.mockito.Mockito.mock(Invoice.class);
        Quotation sentQuotation = org.mockito.Mockito.mock(Quotation.class);
        InvoiceIssueSnapshot snapshot = org.mockito.Mockito.mock(InvoiceIssueSnapshot.class);
        EntityManager entityManager = org.mockito.Mockito.mock(EntityManager.class);
        Session session = org.mockito.Mockito.mock(Session.class);
        Filter branchFilter = org.mockito.Mockito.mock(Filter.class);
        when(entityManager.unwrap(Session.class)).thenReturn(session);
        when(session.getEnabledFilter(com.logicore.olgax.common.security.BranchScope.FILTER))
                .thenReturn(branchFilter);
        when(userRepository.findByEmailIgnoreCase("client@example.test:CLIENT")).thenReturn(Optional.of(actor));
        when(actor.getFullName()).thenReturn("Portal Client");
        when(client.getPortalUser()).thenReturn(actor);
        when(clientRepository.findAllByPortalUserId(7L)).thenReturn(java.util.List.of(client));
        when(clientRepository.findAllByEmailIgnoreCase("client@example.test"))
                .thenReturn(java.util.List.of(client, emailMatchedClient));
        when(emailMatchedClient.getId()).thenReturn(91L);
        when(emailMatchedClient.getOrganization()).thenReturn(organization);
        when(clientRepository.saveAll(java.util.List.of(emailMatchedClient)))
                .thenReturn(java.util.List.of(emailMatchedClient));
        when(invoiceRepository.findAllByClientIdInOrderByIssueDateDesc(
                org.mockito.ArgumentMatchers.eq(java.util.Set.of(90L, 91L))))
                .thenReturn(java.util.List.of(issuedInvoice, draftInvoice));
        when(issuedInvoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);
        when(issuedInvoice.getId()).thenReturn(501L);
        when(issuedInvoice.getInvoiceNumber()).thenReturn("INV-501");
        when(issuedInvoice.getIssueDate()).thenReturn(java.time.LocalDate.now());
        when(issuedInvoice.getDueDate()).thenReturn(java.time.LocalDate.now().plusDays(10));
        when(issuedInvoice.getGrandTotal()).thenReturn(new java.math.BigDecimal("100.00"));
        when(issuedInvoice.getAmountPaid()).thenReturn(java.math.BigDecimal.ZERO);
        when(issuedInvoice.documentDetails()).thenReturn(snapshot);
        when(issuedInvoice.outstanding()).thenReturn(new java.math.BigDecimal("100.00"));
        when(snapshot.getIssuedCurrency()).thenReturn("USD");
        when(draftInvoice.getStatus()).thenReturn(Invoice.InvoiceStatus.DRAFT);
        when(organization.getCurrency()).thenReturn("USD");
        when(paymentRepository.findAllByOrganizationIdAndInvoiceClientIdOrderByPaymentDateDesc(40L, 90L))
                .thenReturn(java.util.List.of());
        when(paymentRepository.findAllByOrganizationIdAndInvoiceClientIdOrderByPaymentDateDesc(40L, 91L))
                .thenReturn(java.util.List.of());
        when(paymentService.isDemoCheckoutEnabled()).thenReturn(false);
        when(quotationRepository.findAllByClientIdInAndStatusInOrderByIssueDateDesc(
                org.mockito.ArgumentMatchers.eq(java.util.Set.of(90L, 91L)),
                org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(java.util.List.of(sentQuotation));
        when(sentQuotation.getId()).thenReturn(701L);
        when(sentQuotation.getQuotationNumber()).thenReturn("QUO-701");
        when(sentQuotation.getIssueDate()).thenReturn(java.time.LocalDate.now());
        when(sentQuotation.getStatus()).thenReturn(Quotation.QuotationStatus.SENT);
        when(sentQuotation.getGrandTotal()).thenReturn(new java.math.BigDecimal("125.00"));
        when(sentQuotation.getCurrency()).thenReturn("USD");
        ClientPortalService dashboardService = new ClientPortalService(
                userRepository, clientRepository, invoiceRepository, quotationRepository,
                paymentRepository, invoicePdfService, paymentService,
                notificationAlertRepository, null, entityManager);
        var authentication = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                "client@example.test:CLIENT", null, java.util.List.of());
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(authentication);

        try {
            var dashboard = dashboardService.getPortalDashboard("unused-fallback");

            assertEquals(1, dashboard.invoices().size());
            assertEquals(501L, dashboard.invoices().get(0).id());
            assertEquals(1, dashboard.quotations().size());
            assertEquals("QUO-701", dashboard.quotations().get(0).quotationNumber());
            verify(quotationRepository).findAllByClientIdInAndStatusInOrderByIssueDateDesc(
                    java.util.Set.of(90L, 91L), java.util.List.of(Quotation.QuotationStatus.SENT,
                            Quotation.QuotationStatus.ACCEPTED, Quotation.QuotationStatus.REJECTED));
            verify(notificationAlertRepository).findClientPortalAlerts(7L, java.util.Set.of(90L, 91L));
            verify(emailMatchedClient).setPortalUser(actor);
            verify(clientRepository).saveAll(java.util.List.of(emailMatchedClient));
            org.mockito.Mockito.verify(session, org.mockito.Mockito.atLeastOnce())
                    .disableFilter(com.logicore.olgax.common.security.BranchScope.FILTER);
            org.mockito.Mockito.verify(session, org.mockito.Mockito.atLeastOnce())
                    .enableFilter(com.logicore.olgax.common.security.BranchScope.FILTER);
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }
}
