package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.payment.dto.RecordPaymentRequest;
import com.logicore.olgax.payment.dto.RefundRequest;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentAnomalyService anomalyService;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private User user;

    @Mock
    private Organization organization;

    private Invoice invoice;

    private PaymentService service;

    @BeforeEach
    void setUp() {
        service = new PaymentService(
                userRepository, invoiceRepository, paymentRepository, anomalyService, auditLogService, false);
        org.mockito.Mockito.lenient()
                .when(userRepository.findByEmailIgnoreCase("admin@example.test")).thenReturn(Optional.of(user));
        org.mockito.Mockito.lenient().when(user.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(9L);
        invoice = Invoice.create(
                organization, mock(Client.class), "INV-4", LocalDate.now(), LocalDate.now().plusDays(10));
        invoice.setId(4L);
        invoice.setGrandTotal(new BigDecimal("100.00"));
        invoice.setAmountPaid(BigDecimal.ZERO);
        invoice.setStatus(Invoice.InvoiceStatus.SENT);
    }

    @Test
    void recordsPartialPaymentAndUpdatesInvoiceBalance() {
        when(invoiceRepository.findForPaymentByIdAndOrganizationId(4L, 9L)).thenReturn(Optional.of(invoice));
        when(anomalyService.evaluate(any(Payment.class))).thenReturn(java.util.List.of());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(11L);
            return payment;
        });

        var response = service.record(
                "admin@example.test",
                new RecordPaymentRequest(4L, new BigDecimal("40.00"), Payment.PaymentMethod.CASH, null, null),
                "127.0.0.1");

        assertEquals(Payment.PaymentStatus.PARTIAL, response.status());
        assertEquals(Invoice.InvoiceStatus.PARTIALLY_PAID, invoice.getStatus());
        assertEquals(new BigDecimal("40.00"), invoice.getAmountPaid());
    }

    @Test
    void rejectsDraftPaymentsBeforeWritingRecords() {
        invoice.setStatus(Invoice.InvoiceStatus.DRAFT);
        when(invoiceRepository.findForPaymentByIdAndOrganizationId(4L, 9L)).thenReturn(Optional.of(invoice));

        assertThrows(ResponseStatusException.class, () -> service.record("admin@example.test",
                new RecordPaymentRequest(4L, new BigDecimal("40.00"), Payment.PaymentMethod.CASH, null, null), null));
        verifyNoInteractions(paymentRepository);
    }

    @Test
    void replaysOfflinePaymentWithoutAllocatingAgain() {
        var request = new RecordPaymentRequest(4L, new BigDecimal("40.00"),
                Payment.PaymentMethod.CASH, null, null, null, "request-1");
        Payment saved = Payment.create(organization, invoice, request.amount(), request.paymentMethod());
        saved.setId(11L);
        saved.setRequestKey("request-1");
        invoice.setAmountPaid(new BigDecimal("40.00"));
        when(invoiceRepository.findForPaymentByIdAndOrganizationId(4L, 9L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.findByOrganizationIdAndInvoiceIdAndRequestKey(9L, 4L, "request-1"))
                .thenReturn(Optional.of(saved));

        assertEquals(11L, service.record("admin@example.test", request, null).id());
        assertEquals(new BigDecimal("40.00"), invoice.getAmountPaid());
        verifyNoInteractions(anomalyService);
    }

    @Test
    void demoCheckoutDoesNotCreateAPayment() {
        service = new PaymentService(
                userRepository, invoiceRepository, paymentRepository, anomalyService, auditLogService, true);
        when(invoiceRepository.findByIdAndOrganizationId(4L, 9L)).thenReturn(Optional.of(invoice));
        var result = service.checkout("admin@example.test",
                new com.logicore.olgax.payment.dto.GatewayCheckoutRequest(4L,
                        com.logicore.olgax.payment.dto.GatewayCheckoutRequest.Provider.STRIPE));
        org.junit.jupiter.api.Assertions.assertTrue(result.demo());
        assertEquals(BigDecimal.ZERO, invoice.getAmountPaid());
        verifyNoInteractions(paymentRepository);
    }

    @Test
    void clientPortalPaymentSettlesInvoiceAndCreatesPayment() {
        service = new PaymentService(
                userRepository, invoiceRepository, paymentRepository, anomalyService, auditLogService, true);
        invoice.setIssuedAt(LocalDateTime.now());
        when(invoiceRepository.findForPaymentByIdAndOrganizationId(4L, 9L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(12L);
            return payment;
        });

        var response = service.payFromPortal(invoice,
                com.logicore.olgax.payment.dto.GatewayCheckoutRequest.Provider.STRIPE);

        assertEquals(Payment.PaymentStatus.COMPLETED, response.status());
        assertEquals(Payment.PaymentMethod.STRIPE, response.paymentMethod());
        assertEquals(new BigDecimal("100.00"), invoice.getAmountPaid());
        assertEquals(Invoice.InvoiceStatus.PAID, invoice.getStatus());
    }

    @Test
    void clientPortalCanRecordAPartialBankTransfer() {
        service = new PaymentService(
                userRepository, invoiceRepository, paymentRepository, anomalyService, auditLogService, true);
        invoice.setIssuedAt(LocalDateTime.now());
        when(invoiceRepository.findForPaymentByIdAndOrganizationId(4L, 9L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(13L);
            return payment;
        });

        var response = service.payFromPortal(
                invoice, new BigDecimal("40.00"), Payment.PaymentMethod.BANK_TRANSFER);

        assertEquals(Payment.PaymentStatus.PARTIAL, response.status());
        assertEquals(Payment.PaymentMethod.BANK_TRANSFER, response.paymentMethod());
        assertEquals(new BigDecimal("40.00"), response.amount());
        assertEquals(new BigDecimal("40.00"), invoice.getAmountPaid());
        assertEquals(Invoice.InvoiceStatus.PARTIALLY_PAID, invoice.getStatus());
    }

    @Test
    void clientPortalRejectsPaymentAboveRemainingBalance() {
        service = new PaymentService(
                userRepository, invoiceRepository, paymentRepository, anomalyService, auditLogService, true);
        invoice.setIssuedAt(LocalDateTime.now());
        when(invoiceRepository.findForPaymentByIdAndOrganizationId(4L, 9L)).thenReturn(Optional.of(invoice));

        assertThrows(ResponseStatusException.class, () -> service.payFromPortal(
                invoice, new BigDecimal("100.01"), Payment.PaymentMethod.STRIPE));
        verifyNoInteractions(paymentRepository);
    }

    @Test
    void refundReversesPaymentAndRestoresOutstandingInvoiceBalance() {
        Payment original = Payment.create(
                organization, invoice, new BigDecimal("100.00"), Payment.PaymentMethod.CASH);
        original.setId(12L);
        original.setStatus(Payment.PaymentStatus.COMPLETED);
        when(paymentRepository.findForUpdateByIdAndOrganizationId(12L, 9L)).thenReturn(Optional.of(original));
        when(invoiceRepository.findForPaymentByIdAndOrganizationId(4L, 9L)).thenReturn(Optional.of(invoice));
        invoice.setAmountPaid(new BigDecimal("100.00"));
        invoice.setStatus(Invoice.InvoiceStatus.PAID);
        when(paymentRepository.sumRefundsByOriginalPayment(9L, 12L, Payment.PaymentStatus.REFUNDED))
                .thenReturn(BigDecimal.ZERO);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(13L);
            return payment;
        });

        var response = service.refund(
                "admin@example.test", 12L,
                new RefundRequest("Customer returned item", new BigDecimal("40.00")), "127.0.0.1");

        assertEquals(Payment.PaymentStatus.REFUNDED, response.status());
        assertEquals(new BigDecimal("60.00"), invoice.getAmountPaid());
        assertEquals(Invoice.InvoiceStatus.PARTIALLY_PAID, invoice.getStatus());
        assertEquals(Payment.PaymentStatus.COMPLETED, original.getStatus());
    }
}
