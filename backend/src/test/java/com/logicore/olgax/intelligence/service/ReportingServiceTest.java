package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.intelligence.dto.FinancialReportResponse.ReportType;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import com.logicore.olgax.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReportingServiceTest {
    @Test
    void agingUsesThePaymentsRecordedByTheHistoricalDate() {
        var users = mock(UserRepository.class);
        var invoices = mock(InvoiceRepository.class);
        var payments = mock(PaymentRepository.class);
        var service = new ReportingService(users, invoices, payments, mock(ExpenseRepository.class));
        var org = Organization.create("Issuer", "owner@example.test", null, "USD");
        ReflectionTestUtils.setField(org, "id", 1L);
        var actor = User.create(org, "Owner", "owner@example.test", "hash", null, RoleType.ADMIN);
        when(users.findByEmailIgnoreCase(actor.getEmail())).thenReturn(Optional.of(actor));

        var asOf = LocalDate.of(2024, 6, 30);
        var client = Client.create(org, "Client", null, null, null, null);
        var invoice = Invoice.create(org, client, "INV-TEST", asOf.minusMonths(2), asOf.minusDays(20));
        invoice.setId(2L);
        invoice.setIssuedAt(invoice.getIssueDate().atStartOfDay());
        invoice.setGrandTotal(new BigDecimal("100.00"));
        invoice.setAmountPaid(new BigDecimal("100.00"));
        invoice.setStatus(Invoice.InvoiceStatus.PAID);
        var first = Payment.create(org, invoice, new BigDecimal("40.00"), Payment.PaymentMethod.BANK_TRANSFER);
        first.setPaymentDate(asOf.minusDays(10).atStartOfDay());
        first.setStatus(Payment.PaymentStatus.PARTIAL);
        var later = Payment.create(org, invoice, new BigDecimal("60.00"), Payment.PaymentMethod.BANK_TRANSFER);
        later.setPaymentDate(asOf.plusDays(1).atStartOfDay());
        later.setStatus(Payment.PaymentStatus.COMPLETED);
        when(invoices.findAllByOrganizationIdOrderByIssueDateDesc(1L)).thenReturn(List.of(invoice));
        when(payments.findAllByOrganizationIdOrderByPaymentDateDesc(1L)).thenReturn(List.of(later, first));

        var report = service.generate(actor.getEmail(), ReportType.AGING_REPORT, asOf.minusDays(1), asOf);

        assertThat(report.rows()).hasSize(1);
        assertThat(report.totals().get("USD total outstanding")).isEqualByComparingTo("60.00");
    }
}
