
package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.InvoiceIssueSnapshot;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.entity.Expense;
import com.logicore.olgax.payment.repository.PaymentRepository;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import com.logicore.olgax.intelligence.dto.CashFlowForecastResponse;
import com.logicore.olgax.intelligence.dto.DashboardSummaryResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    private static final String CURRENCY = "LKR";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private ForecastingService forecastingService;

    @InjectMocks
    private DashboardService dashboardService;

    @Mock
    private User user;

    @Mock
    private Organization organization;

    @Test
    void shouldCalculateTotalRevenueAfterRefunds() {

        String email = "owner@example.com";
        Long organizationId = 40L;

        Payment originalPayment = mock(Payment.class);
        Payment refundPayment = mock(Payment.class);

        prepareOrganization(email, organizationId);

        preparePaymentCurrency(originalPayment);
        preparePaymentCurrency(refundPayment);

        when(paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organizationId))
                .thenReturn(List.of(originalPayment, refundPayment));

        when(expenseRepository.findAllByOrganizationIdOrderByExpenseDateDesc(organizationId))
                .thenReturn(List.of());

        when(invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organizationId))
                .thenReturn(List.of());

        when(originalPayment.getAmount()).thenReturn(new BigDecimal("10000"));
        when(originalPayment.getOriginalPayment()).thenReturn(null);
        when(originalPayment.getStatus()).thenReturn(Payment.PaymentStatus.REFUNDED);
        when(originalPayment.isAnomaly()).thenReturn(false);

        when(refundPayment.getAmount()).thenReturn(new BigDecimal("2000"));
        when(refundPayment.getOriginalPayment()).thenReturn(originalPayment);
        when(refundPayment.getStatus()).thenReturn(Payment.PaymentStatus.REFUNDED);

        when(originalPayment.getPaymentDate()).thenReturn(LocalDateTime.now());
        when(refundPayment.getPaymentDate()).thenReturn(LocalDateTime.now());

        prepareForecast(email);

        DashboardSummaryResponse result = dashboardService.summary(email);

        assertEquals(new BigDecimal("8000.0000"), result.totalRevenue());
    }

    @Test
    void shouldCalculateOutstandingBalanceForOpenInvoices() {

        String email = "owner@example.com";
        Long organizationId = 40L;

        Invoice invoice = mock(Invoice.class);
        Client client = mock(Client.class);

        prepareOrganization(email, organizationId);
        prepareInvoiceCurrency(invoice);

        when(invoice.getClient()).thenReturn(client);
        when(client.getName()).thenReturn("Test Client");

        when(paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organizationId))
                .thenReturn(List.of());

        when(expenseRepository.findAllByOrganizationIdOrderByExpenseDateDesc(organizationId))
                .thenReturn(List.of());

        when(invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organizationId))
                .thenReturn(List.of(invoice));

        when(invoice.getGrandTotal()).thenReturn(new BigDecimal("15000"));
        when(invoice.getAmountPaid()).thenReturn(new BigDecimal("5000"));
        when(invoice.getStatus()).thenReturn(Invoice.InvoiceStatus.SENT);

        prepareForecast(email);

        DashboardSummaryResponse result = dashboardService.summary(email);

        assertEquals(new BigDecimal("10000.0000"), result.outstandingBalance());
    }

    @Test
    void shouldCalculateMonthlyExpensesAndNetProfit() {

        String email = "owner@example.com";
        Long organizationId = 40L;

        Payment payment = mock(Payment.class);
        Expense expense = mock(Expense.class);

        prepareOrganization(email, organizationId);
        preparePaymentCurrency(payment);

        when(paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organizationId))
                .thenReturn(List.of(payment));

        when(expenseRepository.findAllByOrganizationIdOrderByExpenseDateDesc(organizationId))
                .thenReturn(List.of(expense));

        when(invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organizationId))
                .thenReturn(List.of());

        when(payment.getAmount()).thenReturn(new BigDecimal("20000"));
        when(payment.getPaymentDate()).thenReturn(LocalDateTime.now());
        when(payment.getOriginalPayment()).thenReturn(null);
        when(payment.getStatus()).thenReturn(Payment.PaymentStatus.COMPLETED);
        when(payment.isAnomaly()).thenReturn(false);

        when(expense.getAmount()).thenReturn(new BigDecimal("8000"));
        when(expense.getPaidOn()).thenReturn(LocalDate.now());
        when(expense.getCurrency()).thenReturn(CURRENCY);

        prepareForecast(email);

        DashboardSummaryResponse result = dashboardService.summary(email);

        assertEquals(new BigDecimal("8000.0000"), result.monthlyExpenses());
        assertEquals(new BigDecimal("12000.0000"), result.netProfit());
    }

    @Test
    void shouldExcludePendingFailedAndAnomalousPaymentsFromRevenue() {

        String email = "owner@example.com";
        Long organizationId = 40L;

        Payment completedPayment = mock(Payment.class);
        Payment pendingPayment = mock(Payment.class);
        Payment failedPayment = mock(Payment.class);
        Payment anomalousPayment = mock(Payment.class);

        prepareOrganization(email, organizationId);

        preparePaymentCurrency(completedPayment);
        preparePaymentCurrency(pendingPayment);
        preparePaymentCurrency(failedPayment);
        preparePaymentCurrency(anomalousPayment);

        when(paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organizationId))
                .thenReturn(List.of(
                        completedPayment,
                        pendingPayment,
                        failedPayment,
                        anomalousPayment));

        when(expenseRepository.findAllByOrganizationIdOrderByExpenseDateDesc(organizationId))
                .thenReturn(List.of());

        when(invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organizationId))
                .thenReturn(List.of());

        when(completedPayment.getAmount()).thenReturn(new BigDecimal("20000"));
        when(completedPayment.getPaymentDate()).thenReturn(LocalDateTime.now());
        when(completedPayment.getOriginalPayment()).thenReturn(null);
        when(completedPayment.getStatus()).thenReturn(Payment.PaymentStatus.COMPLETED);
        when(completedPayment.isAnomaly()).thenReturn(false);

        when(pendingPayment.getPaymentDate()).thenReturn(LocalDateTime.now());
        when(pendingPayment.getOriginalPayment()).thenReturn(null);
        when(pendingPayment.getStatus()).thenReturn(Payment.PaymentStatus.PENDING);
        when(pendingPayment.isAnomaly()).thenReturn(false);

        when(failedPayment.getPaymentDate()).thenReturn(LocalDateTime.now());
        when(failedPayment.getOriginalPayment()).thenReturn(null);
        when(failedPayment.getStatus()).thenReturn(Payment.PaymentStatus.FAILED);
        when(failedPayment.isAnomaly()).thenReturn(false);

        when(anomalousPayment.getPaymentDate()).thenReturn(LocalDateTime.now());
        when(anomalousPayment.getOriginalPayment()).thenReturn(null);
        when(anomalousPayment.isAnomaly()).thenReturn(true);

        prepareForecast(email);

        DashboardSummaryResponse result = dashboardService.summary(email);

        assertEquals(new BigDecimal("20000.0000"), result.totalRevenue());
    }

    private void prepareOrganization(String email, Long organizationId) {
        when(userRepository.findByEmailIgnoreCase(email))
                .thenReturn(Optional.of(user));

        when(user.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);
        when(organization.getCurrency()).thenReturn(CURRENCY);
    }

    private void prepareInvoiceCurrency(Invoice invoice) {
        InvoiceIssueSnapshot snapshot = mock(InvoiceIssueSnapshot.class);

        when(invoice.documentDetails()).thenReturn(snapshot);
        when(snapshot.getIssuedCurrency()).thenReturn(CURRENCY);
    }

    private void preparePaymentCurrency(Payment payment) {
        Invoice invoice = mock(Invoice.class);

        prepareInvoiceCurrency(invoice);

        when(payment.getInvoice()).thenReturn(invoice);
    }

    private void prepareForecast(String email) {
        when(forecastingService.getForecastForOrganization(organization))
                .thenReturn(new CashFlowForecastResponse(
                        LocalDateTime.now(),
                        List.of(),
                        List.of(),
                        BigDecimal.ZERO));

        when(forecastingService.insights(email)).thenReturn(List.of());
    }
}