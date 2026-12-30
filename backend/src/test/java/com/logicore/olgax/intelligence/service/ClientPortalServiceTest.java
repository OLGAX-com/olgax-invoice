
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
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.PaymentRepository;
import com.logicore.olgax.payment.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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

    @Mock
    private Payment payment;

    private ClientPortalService service;

    @BeforeEach
    void setUp() {
        service = new ClientPortalService(
                userRepository,
                clientRepository,
                invoiceRepository,
                paymentRepository,
                invoicePdfService,
                paymentService);

        when(userRepository.findByEmailIgnoreCase("client@example.test"))
                .thenReturn(Optional.of(actor));
        when(actor.getRole()).thenReturn(RoleType.CLIENT);
        when(actor.getId()).thenReturn(7L);
        when(actor.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(40L);
        when(clientRepository.findByPortalUserIdAndOrganizationId(7L, 40L))
                .thenReturn(Optional.of(client));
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

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.invoicePdf("client@example.test", 501L));

        verifyNoInteractions(invoicePdfService);
    }

    private void preparePayment(Payment.PaymentStatus status) {
        when(paymentRepository.findByIdAndOrganizationId(501L, 40L))
                .thenReturn(Optional.of(payment));
        when(payment.getInvoice()).thenReturn(invoice);
        when(invoice.getClient()).thenReturn(client);
        when(invoice.isVisibleInPortal()).thenReturn(true);
        when(payment.getStatus()).thenReturn(status);
    }

    @Test
    void receiptIsAllowedForCompletedPayment() {
        byte[] pdf = new byte[] { 1, 2, 3 };
        preparePayment(Payment.PaymentStatus.COMPLETED);
        when(paymentService.receipt("client@example.test", 501L)).thenReturn(pdf);

        byte[] result = service.paymentReceipt("client@example.test", 501L);

        assertArrayEquals(pdf, result);
        verify(paymentService).receipt("client@example.test", 501L);
    }

    @Test
    void receiptIsAllowedForPartialPayment() {
        byte[] pdf = new byte[] { 4, 5, 6 };
        preparePayment(Payment.PaymentStatus.PARTIAL);
        when(paymentService.receipt("client@example.test", 501L)).thenReturn(pdf);

        byte[] result = service.paymentReceipt("client@example.test", 501L);

        assertArrayEquals(pdf, result);
        verify(paymentService).receipt("client@example.test", 501L);
    }

    @Test
    void receiptIsRejectedForPendingPayment() {
        preparePayment(Payment.PaymentStatus.PENDING);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.paymentReceipt("client@example.test", 501L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(paymentService, never()).receipt("client@example.test", 501L);
    }

    @Test
    void receiptIsRejectedForFailedPayment() {
        preparePayment(Payment.PaymentStatus.FAILED);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.paymentReceipt("client@example.test", 501L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(paymentService, never()).receipt("client@example.test", 501L);
    }

    @Test
    void receiptIsRejectedForRefundedPayment() {
        preparePayment(Payment.PaymentStatus.REFUNDED);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.paymentReceipt("client@example.test", 501L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(paymentService, never()).receipt("client@example.test", 501L);
    }

    @Test
    void receiptIsRejectedWhenPaymentDoesNotBelongToClient() {
        Client anotherClient = mock(Client.class);

        when(paymentRepository.findByIdAndOrganizationId(501L, 40L))
                .thenReturn(Optional.of(payment));
        when(payment.getInvoice()).thenReturn(invoice);
        when(invoice.getClient()).thenReturn(anotherClient);
        when(anotherClient.getId()).thenReturn(91L);

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.paymentReceipt("client@example.test", 501L));

        verify(paymentService, never()).receipt("client@example.test", 501L);
    }
}
