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

/**
 * Provides the duplicate detector service for the Billing module.
 *
 * @author Olgax development team
 */
@Service
public class DuplicateDetector {

    private final InvoiceRepository invoiceRepository;

/**
 * Executes the duplicate detector operation for this service.
 * @param invoiceRepository input supplied for the operation
 */
    public DuplicateDetector(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

/**
 * Executes the hash signature operation for this service.
 * @param clientId input supplied for the operation
 * @param grandTotal input supplied for the operation
 * @param issueDate input supplied for the operation
 * @return the operation result
 */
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

/**
 * Executes the find duplicate operation for this service.
 * @param organizationId input supplied for the operation
 * @param clientId input supplied for the operation
 * @param grandTotal input supplied for the operation
 * @param issueDate input supplied for the operation
 * @param excludedInvoiceId input supplied for the operation
 * @return the operation result
 */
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

    public record Match(String hashSignature, Invoice invoice) {
/**
 * Executes the found operation for this service.
 * @return the operation result
 */
        public boolean found() {
            return invoice != null;
        }
    }
}
