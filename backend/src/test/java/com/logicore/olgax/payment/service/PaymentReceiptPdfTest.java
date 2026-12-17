package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.payment.entity.Payment;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentReceiptPdfTest {
    @Test
    void requiresAConfirmedPaymentBeforeGeneratingAReceipt() {
        var organization = Organization.create("Issuer", null, null, "USD");
        var client = Client.create(organization, "Client", null, null, null, null);
        var invoice = Invoice.create(organization, client, "INV-TEST", LocalDate.now(), LocalDate.now().plusDays(30));
        var payment = Payment.create(organization, invoice, new BigDecimal("40.00"), Payment.PaymentMethod.BANK_TRANSFER);
        payment.setId(25L);
        payment.setPaymentDate(LocalDate.now().atStartOfDay());
        payment.setStatus(Payment.PaymentStatus.PENDING);
        assertThatThrownBy(() -> PaymentReceiptPdf.generate(payment)).isInstanceOf(ResponseStatusException.class);

        payment.setStatus(Payment.PaymentStatus.PARTIAL);
        assertThat(new String(PaymentReceiptPdf.generate(payment), StandardCharsets.ISO_8859_1)).startsWith("%PDF");
    }
}
