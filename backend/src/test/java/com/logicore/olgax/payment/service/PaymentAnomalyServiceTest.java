package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.PaymentRepository;
import com.logicore.olgax.intelligence.repository.NotificationAlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentAnomalyServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private NotificationAlertRepository alertRepository;

    @Mock
    private Payment payment;

    @Mock
    private Invoice invoice;

    @Mock
    private Organization organization;

    private PaymentAnomalyService service;

    @BeforeEach
    void setUp() {
        service = new PaymentAnomalyService(paymentRepository, alertRepository);
        when(payment.getOrganization()).thenReturn(organization);
        when(payment.getInvoice()).thenReturn(invoice);
        when(organization.getId()).thenReturn(7L);
    }

    @Test
    void flagsAmountAboveRemainingBalance() {
        when(payment.getAmount()).thenReturn(new BigDecimal("125.00"));
        when(invoice.getGrandTotal()).thenReturn(new BigDecimal("100.00"));
        when(invoice.getAmountPaid()).thenReturn(new BigDecimal("0.00"));
        when(invoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);
        when(paymentRepository.averageAmountByOrganizationAndStatusIn(
                org.mockito.ArgumentMatchers.eq(7L), org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(Optional.empty());
        assertTrue(service.evaluate(payment).contains(
                "Payment amount exceeds the invoice's remaining balance"));
    }

    @Test
    void flagsTransactionsAboveThreeTimesOrganizationAverage() {
        when(payment.getAmount()).thenReturn(new BigDecimal("301.00"));
        when(invoice.getGrandTotal()).thenReturn(new BigDecimal("1000.00"));
        when(invoice.getAmountPaid()).thenReturn(new BigDecimal("0.00"));
        when(invoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);
        when(paymentRepository.averageAmountByOrganizationAndStatusIn(
                org.mockito.ArgumentMatchers.eq(7L), org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(Optional.of(new BigDecimal("100.00")));

        assertTrue(service.evaluate(payment).stream().anyMatch(
                reason -> reason.startsWith("Transaction amount is unusually high")));
    }

    @Test
    void identifiesDuplicateOrganizationGatewayReference() {
        when(payment.getAmount()).thenReturn(new BigDecimal("125.00"));
        when(payment.getId()).thenReturn(null);
        when(payment.getGatewayReference()).thenReturn("gateway-ref-1");
        when(invoice.getGrandTotal()).thenReturn(new BigDecimal("1000.00"));
        when(invoice.getAmountPaid()).thenReturn(new BigDecimal("0.00"));
        when(invoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);
        when(paymentRepository.existsByOrganizationAndGatewayReferenceValue(
                7L, "gateway-ref-1", null))
                .thenReturn(true);

        assertTrue(service.evaluate(payment).contains(
                "Gateway reference has already been used by this organization"));
    }
    @Test
    void normalizesGatewayReferenceBeforeDuplicateCheck() {
        when(payment.getAmount()).thenReturn(new BigDecimal("125.00"));
        when(payment.getGatewayReference()).thenReturn("  TXN001  ");

        when(invoice.getGrandTotal()).thenReturn(new BigDecimal("1000.00"));
        when(invoice.getAmountPaid()).thenReturn(BigDecimal.ZERO);
        when(invoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);

        when(paymentRepository.existsByOrganizationAndGatewayReferenceValue(
                7L, "TXN001", 0L))
                .thenReturn(true);

        assertTrue(service.evaluate(payment).contains(
                "Gateway reference has already been used by this organization"));
    }

    @Test
    void usesEvidenceWhenGatewayReferenceIsBlank() {
        when(payment.getAmount()).thenReturn(new BigDecimal("125.00"));
        when(payment.getGatewayReference()).thenReturn("   ");
        when(payment.getGatewayReferenceEvidence()).thenReturn("  TXN002  ");

        when(invoice.getGrandTotal()).thenReturn(new BigDecimal("1000.00"));
        when(invoice.getAmountPaid()).thenReturn(BigDecimal.ZERO);
        when(invoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);

        when(paymentRepository.existsByOrganizationAndGatewayReferenceValue(
                7L, "TXN002", 0L))
                .thenReturn(true);

        assertTrue(service.evaluate(payment).contains(
                "Gateway reference has already been used by this organization"));
    }
}
