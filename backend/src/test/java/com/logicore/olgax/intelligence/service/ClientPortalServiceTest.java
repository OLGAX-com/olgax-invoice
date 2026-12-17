package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.service.InvoicePdfService;
import com.logicore.olgax.payment.repository.PaymentRepository;
import com.logicore.olgax.payment.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
        when(userRepository.findByEmailIgnoreCase("client@example.test")).thenReturn(Optional.of(actor));
        when(actor.getRole()).thenReturn(RoleType.CLIENT);
        when(actor.getId()).thenReturn(7L);
        when(actor.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(40L);
        when(clientRepository.findByPortalUserIdAndOrganizationId(7L, 40L)).thenReturn(Optional.of(client));
        when(client.getOrganization()).thenReturn(organization);
        when(client.getId()).thenReturn(90L);
        when(client.isActive()).thenReturn(true);
    }

    @Test
    void invoicePdfLookupUsesTheAuthenticatedClientsOrganizationAndClientIds() {
        byte[] pdf = new byte[] { 1, 2, 3 };
        when(invoiceRepository.findByIdAndOrganizationIdAndClientId(501L, 40L, 90L))
                .thenReturn(Optional.of(invoice));
        when(invoice.isVisibleInPortal()).thenReturn(true);
        when(invoicePdfService.generate(invoice)).thenReturn(pdf);

        byte[] result = service.invoicePdf("client@example.test", 501L);

        assertArrayEquals(pdf, result);
        verify(invoiceRepository).findByIdAndOrganizationIdAndClientId(501L, 40L, 90L);
    }

    @Test
    void draftOrUnpublishedPdfIsUnavailableEvenToItsClient() {
        when(invoiceRepository.findByIdAndOrganizationIdAndClientId(501L, 40L, 90L))
                .thenReturn(Optional.of(invoice));

        org.junit.jupiter.api.Assertions.assertThrows(com.logicore.olgax.common.exception.ResourceNotFoundException.class,
                () -> service.invoicePdf("client@example.test", 501L));
        org.mockito.Mockito.verifyNoInteractions(invoicePdfService);
    }
}
