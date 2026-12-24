package com.logicore.olgax.billing.service;

import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * Provides the invoice delivery service service for the Billing module.
 *
 * @author Olgax development team
 */
@Service
public class InvoiceDeliveryService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final InvoiceRepository invoices;
    private final InvoicePdfService pdfs;
    private final JavaMailSender mail;

    public InvoiceDeliveryService(JdbcTemplate jdbc, TransactionTemplate transactions,
                                  InvoiceRepository invoices, InvoicePdfService pdfs, JavaMailSender mail) {
        this.jdbc = jdbc;
        this.transactions = transactions;
        this.invoices = invoices;
        this.pdfs = pdfs;
        this.mail = mail;
    }

    public void queue(Invoice invoice, String recipient) {
        Long invoiceId = invoice.getId();
        if (!jdbc.queryForList("""
                SELECT id FROM invoice_deliveries
                WHERE invoice_id = ? AND status IN ('QUEUED', 'SENDING') FOR UPDATE
                """, Long.class, invoiceId).isEmpty()) {
            return;
        }
        insert(invoice, recipient, "QUEUED");
    }

    public void recordManualDelivery(Invoice invoice) {
        insert(invoice, null, "DELIVERED_MANUALLY");
    }

    public String latestStatus(Invoice invoice) {
        if (invoice.getId() == null) {
            return null;
        }
        return jdbc.queryForList("SELECT status FROM invoice_deliveries WHERE invoice_id = ? ORDER BY id DESC LIMIT 1",
                String.class, invoice.getId()).stream().findFirst().orElse(null);
    }

    private void insert(Invoice invoice, String recipient, String status) {
        jdbc.update("""
                INSERT INTO invoice_deliveries (organization_id, branch_id, invoice_id, recipient, status)
                SELECT organization_id, branch_id, id, ?, ? FROM invoices WHERE id = ? AND organization_id = ?
                """, recipient, status, invoice.getId(), invoice.getOrganization().getId());
    }

    @Scheduled(fixedDelayString = "${app.invoice.delivery-poll-ms:30000}")
    public void sendQueued() {
        jdbc.update("""
                UPDATE invoice_deliveries SET status = 'UNKNOWN', updated_at = CURRENT_TIMESTAMP(6)
                WHERE status = 'SENDING' AND updated_at < CURRENT_TIMESTAMP(6) - INTERVAL 1 HOUR
                """);
        List<Delivery> queued = jdbc.query("""
                SELECT id, invoice_id, organization_id, recipient FROM invoice_deliveries
                WHERE status = 'QUEUED' ORDER BY id LIMIT 25
                """, (row, index) -> new Delivery(row.getLong("id"), row.getLong("invoice_id"),
                row.getLong("organization_id"), row.getString("recipient")));
        for (Delivery delivery : queued) {
            if (jdbc.update("""
                    UPDATE invoice_deliveries SET status = 'SENDING', updated_at = CURRENT_TIMESTAMP(6)
                    WHERE id = ? AND status = 'QUEUED'
                    """, delivery.id()) == 1) {
                send(delivery);
            }
        }
    }

    private void send(Delivery delivery) {
        String outcome;
        try {
            MimeMessage message = transactions.execute(ignored ->
                    invoices.findByIdAndOrganizationId(delivery.invoiceId(), delivery.organizationId())
                            .filter(invoice -> invoice.getIssuedAt() != null && invoice.getVoidedAt() == null)
                            .map(invoice -> message(invoice, delivery.recipient()))
                            .orElse(null));
            if (message != null) {
                mail.send(message);
                outcome = "SENT";
            } else {
                outcome = "CANCELLED";
            }
        } catch (RuntimeException exception) {
            outcome = "FAILED";
        }
        jdbc.update("""
                UPDATE invoice_deliveries SET status = ?, updated_at = CURRENT_TIMESTAMP(6)
                WHERE id = ? AND status IN ('SENDING', 'UNKNOWN')
                """, outcome, delivery.id());
    }

    MimeMessage message(Invoice invoice, String recipient) {
        try {
            MimeMessage mailMessage = mail.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mailMessage, true, "UTF-8");
            helper.setTo(recipient);
            var snapshot = invoice.documentDetails();
            if (snapshot.getIssuerEmail() != null) {
                helper.setFrom(snapshot.getIssuerEmail());
            }
            helper.setSubject("Invoice " + invoice.getInvoiceNumber() + " from " + snapshot.getIssuerName());
            helper.setText("Please find invoice " + invoice.getInvoiceNumber() + " attached. The amount due is "
                    + invoice.outstanding() + " " + snapshot.getIssuedCurrency() + ".");
            helper.addAttachment(invoice.getInvoiceNumber() + ".pdf",
                    new ByteArrayResource(pdfs.generate(invoice)), "application/pdf");
            return mailMessage;
        } catch (MessagingException exception) {
            throw new IllegalStateException("Unable to prepare invoice email", exception);
        }
    }

    private record Delivery(Long id, Long invoiceId, Long organizationId, String recipient) {}
}
