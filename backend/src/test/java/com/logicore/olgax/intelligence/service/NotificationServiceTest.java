
package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.intelligence.entity.NotificationAlert;
import com.logicore.olgax.intelligence.repository.NotificationAlertRepository;
import com.logicore.olgax.intelligence.repository.ReminderRuleRepository;
import com.logicore.olgax.payment.entity.Payment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private NotificationAlertRepository alertRepository;

    @Mock
    private ReminderRuleRepository reminderRuleRepository;

    @Mock
    private Organization organization;

    @Mock
    private Client client;

    @Mock
    private Invoice invoice;

    @Mock
    private Payment payment;

    private NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(
                userRepository,
                clientRepository,
                invoiceRepository,
                alertRepository,
                reminderRuleRepository
        );
    }

    @Test
    void createsConfirmationForCompletedPayment() {
        preparePayment(Payment.PaymentStatus.COMPLETED);

        service.createPaymentConfirmation(payment);

        verifySavedConfirmation();
    }

    @Test
    void createsConfirmationForPartialPayment() {
        preparePayment(Payment.PaymentStatus.PARTIAL);

        service.createPaymentConfirmation(payment);

        verifySavedConfirmation();
    }

    @Test
    void doesNotCreateConfirmationForPendingPayment() {
        when(payment.getStatus())
                .thenReturn(Payment.PaymentStatus.PENDING);

        service.createPaymentConfirmation(payment);

        verify(alertRepository, never()).save(any(NotificationAlert.class));
    }

    @Test
    void doesNotCreateConfirmationWhenPaymentIsNull() {
        service.createPaymentConfirmation(null);

        verify(alertRepository, never()).save(any(NotificationAlert.class));
    }

    @Test
    void doesNotCreateConfirmationWhenInvoiceIsNull() {
        when(payment.getStatus()).thenReturn(Payment.PaymentStatus.COMPLETED);
        when(payment.getInvoice()).thenReturn(null);

        service.createPaymentConfirmation(payment);

        verify(alertRepository, never()).save(any(NotificationAlert.class));
    }

    @Test
    void doesNotCreateConfirmationWhenInvoiceHasNoClient() {
        when(payment.getStatus()).thenReturn(Payment.PaymentStatus.COMPLETED);
        when(payment.getInvoice()).thenReturn(invoice);
        when(invoice.getClient()).thenReturn(null);

        service.createPaymentConfirmation(payment);

        verify(alertRepository, never()).save(any(NotificationAlert.class));
    }

    private void preparePayment(Payment.PaymentStatus status) {
        when(payment.getStatus()).thenReturn(status);
        when(payment.getInvoice()).thenReturn(invoice);
        when(invoice.getClient()).thenReturn(client);
        when(payment.getAmount()).thenReturn(new BigDecimal("250.00"));
        when(invoice.getInvoiceNumber()).thenReturn("INV-TEST-001");
        when(payment.getPaymentMethod())
                .thenReturn(Payment.PaymentMethod.BANK_TRANSFER);
        when(payment.getOrganization()).thenReturn(organization);
    }

    private void verifySavedConfirmation() {
        ArgumentCaptor<NotificationAlert> captor =
                ArgumentCaptor.forClass(NotificationAlert.class);

        verify(alertRepository).save(captor.capture());

        NotificationAlert alert = captor.getValue();

        assertEquals(
                NotificationAlert.AlertType.PAYMENT_CONFIRMED,
                alert.getType()
        );
        assertEquals("Payment received successfully", alert.getTitle());
        assertEquals(
                "We have received your payment of 250.00 for invoice INV-TEST-001 via BANK_TRANSFER.",
                alert.getMessage()
        );

        assertSame(organization, alert.getOrganization());
        assertSame(client, alert.getClient());
        assertSame(invoice, alert.getInvoice());
        assertSame(payment, alert.getPayment());
        assertFalse(alert.isRead());
    }
}
