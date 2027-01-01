package com.logicore.olgax.billing.service;

import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;

@Service
/** Provides DuplicateDetector billing operations. */
public class DuplicateDetector {

    private final InvoiceRepository invoiceRepository;

    public DuplicateDetector(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    public String hashSignature(Long clientId, BigDecimal grandTotal, LocalDate issueDate) {
        String normalizedTotal = grandTotal.stripTrailingZeros().toPlainString();
        String payload = clientId + "|" + normalizedTotal + "|" + issueDate;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required to detect duplicate invoices", exception);
        }
    }

    public Match findDuplicate(
            Long organizationId,
            Long clientId,
            BigDecimal grandTotal,
            LocalDate issueDate,
            Long excludedInvoiceId) {
        String signature = hashSignature(clientId, grandTotal, issueDate);
        Invoice exactMatch = invoiceRepository
                .findFirstByOrganizationIdAndHashSignature(organizationId, signature)
                .filter(invoice -> invoice.getStatus() != Invoice.InvoiceStatus.CANCELLED)
                .filter(invoice -> !invoice.getId().equals(excludedInvoiceId))
                .orElse(null);
        if (exactMatch != null) {
            return new Match(signature, exactMatch);
        }
        List<Invoice> nearbyMatches = invoiceRepository.findPotentialDuplicates(
                organizationId,
                clientId,
                grandTotal,
                issueDate.minusDays(7),
                issueDate.plusDays(7),
                Invoice.InvoiceStatus.CANCELLED,
                excludedInvoiceId);
        return new Match(signature, nearbyMatches.isEmpty() ? null : nearbyMatches.get(0));
    }

/** Provides Match billing operations. */
    public record Match(String hashSignature, Invoice invoice) {
        public boolean found() {
            return invoice != null;
        }
    }
}
