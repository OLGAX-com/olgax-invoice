package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.dto.InvoiceRequest;
import com.logicore.olgax.billing.dto.InvoiceResponse;
import com.logicore.olgax.billing.dto.LineItemResponse;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.InvoiceItem;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.entity.QuotationItem;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class InvoiceService {

    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingCalculationService billingCalculationService;
    private final DuplicateDetector duplicateDetector;
    private final InvoicePdfService invoicePdfService;
    private final JavaMailSender mailSender;
    private final AuditLogService auditLogService;
    private final int paymentTermsDays;

    public InvoiceService(
            UserRepository userRepository,
            InvoiceRepository invoiceRepository,
            BillingCalculationService billingCalculationService,
            DuplicateDetector duplicateDetector,
            InvoicePdfService invoicePdfService,
            JavaMailSender mailSender,
            AuditLogService auditLogService,
            @Value("${app.invoice.payment-terms-days:30}") int paymentTermsDays) {
        this.userRepository = userRepository;
        this.invoiceRepository = invoiceRepository;
        this.billingCalculationService = billingCalculationService;
        this.duplicateDetector = duplicateDetector;
        this.invoicePdfService = invoicePdfService;
        this.mailSender = mailSender;
        this.auditLogService = auditLogService;
        if (paymentTermsDays < 1 || paymentTermsDays > 365) {
            throw new IllegalArgumentException("Invoice payment terms must be between 1 and 365 days");
        }
        this.paymentTermsDays = paymentTermsDays;
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> list(String email, Invoice.InvoiceStatus status, Long clientId) {
        Long organizationId = getActor(email).getOrganization().getId();
        return invoiceRepository.findOrganizationInvoices(
                        organizationId, status, clientId, PageRequest.of(
                                0, 200, Sort.by(Sort.Direction.DESC, "issueDate")))
                .getContent().stream().map(invoice -> response(invoice, false, null)).toList();
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(String email, Long id) {
        User actor = getActor(email);
        return response(getInvoice(actor.getOrganization().getId(), id), false, null);
    }

    @Transactional
    public InvoiceResponse create(String email, InvoiceRequest request, String ipAddress) {
        User actor = getActor(email);
        LocalDate issueDate = request.issueDate() == null ? LocalDate.now() : request.issueDate();
        validateDates(issueDate, request.dueDate());
        BillingCalculationService.Calculation calculation = billingCalculationService.calculate(
                actor.getOrganization(), request.clientId(), request.items(),
                request.discountId(), request.taxId(), issueDate, request.applyEarlyPaymentDiscount());
        String invoiceNumber = nextInvoiceNumber(actor);
        DuplicateDetector.Match duplicate = duplicateDetector.findDuplicate(
                actor.getOrganization().getId(), calculation.client().getId(),
                calculation.grandTotal(), issueDate, null);
        if (duplicate.found() && !request.overrideDuplicate()) {
            Invoice preview = invoiceFromCalculation(
                    actor, calculation, invoiceNumber, issueDate, request.dueDate(), request.notes());
            auditLogService.record(
                    "INVOICE_DUPLICATE_WARNING", actor, "Invoice", duplicate.invoice().getId().toString(),
                    ipAddress, null, null, "WARNING");
            return response(preview, true, duplicate.invoice().getInvoiceNumber());
        }
        Invoice invoice = invoiceFromCalculation(
                actor, calculation, invoiceNumber, issueDate, request.dueDate(), request.notes());
        invoice.setHashSignature(duplicate.hashSignature());
        Invoice saved = invoiceRepository.save(invoice);
        auditLogService.record(
                "INVOICE_CREATED", actor, "Invoice", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(saved, false, duplicate.found() ? duplicate.invoice().getInvoiceNumber() : null);
    }

    @Transactional
    public InvoiceResponse update(String email, Long id, InvoiceRequest request, String ipAddress) {
        User actor = getActor(email);
        Invoice invoice = getInvoice(actor.getOrganization().getId(), id);
        if (invoice.getStatus() != Invoice.InvoiceStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft invoices can be edited");
        }
        LocalDate issueDate = request.issueDate() == null ? invoice.getIssueDate() : request.issueDate();
        validateDates(issueDate, request.dueDate());
        BillingCalculationService.Calculation calculation = billingCalculationService.calculate(
                actor.getOrganization(), request.clientId(), request.items(),
                request.discountId(), request.taxId(), issueDate, request.applyEarlyPaymentDiscount());
        DuplicateDetector.Match duplicate = duplicateDetector.findDuplicate(
                actor.getOrganization().getId(), calculation.client().getId(),
                calculation.grandTotal(), issueDate, invoice.getId());
        if (duplicate.found() && !request.overrideDuplicate()) {
            Invoice preview = invoiceFromCalculation(
                    actor, calculation, invoice.getInvoiceNumber(), issueDate, request.dueDate(), request.notes());
            return response(preview, true, duplicate.invoice().getInvoiceNumber());
        }
        applyCalculation(invoice, calculation);
        invoice.setClient(calculation.client());
        invoice.setIssueDate(issueDate);
        invoice.setDueDate(request.dueDate());
        invoice.setNotes(normalize(request.notes()));
        invoice.setHashSignature(duplicate.hashSignature());
        auditLogService.record(
                "INVOICE_UPDATED", actor, "Invoice", invoice.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(invoice, false, duplicate.found() ? duplicate.invoice().getInvoiceNumber() : null);
    }

    @Transactional
    public InvoiceResponse createFromQuotation(
            String email, Quotation quotation, boolean overrideDuplicate, String ipAddress) {
        User actor = getActor(email);
        if (!actor.getOrganization().getId().equals(quotation.getOrganization().getId())) {
            throw new ResourceNotFoundException("Quotation", "id", quotation.getId());
        }
        Invoice existing = invoiceRepository.findByQuotationIdAndOrganizationId(
                quotation.getId(), actor.getOrganization().getId()).orElse(null);
        if (existing != null) {
            return response(existing, false, null);
        }
        LocalDate issueDate = LocalDate.now();
        Invoice invoice = Invoice.create(
                actor.getOrganization(),
                quotation.getClient(),
                nextInvoiceNumber(actor),
                issueDate,
                issueDate.plusDays(paymentTermsDays));
        invoice.setQuotation(quotation);
        invoice.setSubtotal(quotation.getSubtotal());
        invoice.setDiscountTotal(quotation.getDiscountTotal());
        invoice.setDiscountLabel(quotation.getDiscountLabel());
        invoice.setTaxTotal(quotation.getTaxTotal());
        invoice.setTaxLabel(quotation.getTaxLabel());
        invoice.setTaxRate(quotation.getTaxRate());
        invoice.setGrandTotal(quotation.getGrandTotal());
        invoice.setNotes(quotation.getNotes());
        for (QuotationItem item : quotation.getItems()) {
            invoice.getItems().add(InvoiceItem.create(
                    invoice, item.getPricingItem(), item.getDescription(), item.getQuantity(), item.getUnitPrice()));
        }
        DuplicateDetector.Match duplicate = duplicateDetector.findDuplicate(
                actor.getOrganization().getId(), quotation.getClient().getId(),
                invoice.getGrandTotal(), issueDate, null);
        if (duplicate.found() && !overrideDuplicate) {
            return response(invoice, true, duplicate.invoice().getInvoiceNumber());
        }
        invoice.setHashSignature(duplicate.hashSignature());
        Invoice saved = invoiceRepository.save(invoice);
        auditLogService.record(
                "INVOICE_CREATED_FROM_QUOTATION", actor, "Invoice", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(saved, false, duplicate.found() ? duplicate.invoice().getInvoiceNumber() : null);
    }

    @Transactional
    public InvoiceResponse send(String email, Long id, String ipAddress) {
        User actor = getActor(email);
        Invoice invoice = getInvoice(actor.getOrganization().getId(), id);
        Invoice.InvoiceStatus previousStatus = invoice.getStatus();
        if (invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED
                || invoice.getStatus() == Invoice.InvoiceStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This invoice cannot be sent");
        }
        if (invoice.getClient().getEmail() == null || invoice.getClient().getEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The client does not have an email address");
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(invoice.getClient().getEmail());
            if (invoice.getOrganization().getEmail() != null) {
                helper.setFrom(invoice.getOrganization().getEmail());
            }
            helper.setSubject("Invoice " + invoice.getInvoiceNumber() + " from "
                    + invoice.getOrganization().getName());
            helper.setText("Please find invoice " + invoice.getInvoiceNumber()
                    + " attached. The amount due is " + invoice.getGrandTotal()
                    + " " + invoice.getOrganization().getCurrency() + ".");
            helper.addAttachment(
                    invoice.getInvoiceNumber() + ".pdf",
                    new ByteArrayResource(invoicePdfService.generate(invoice)),
                    "application/pdf");
            mailSender.send(message);
        } catch (MessagingException | MailException exception) {
            throw new IllegalStateException("Invoice email could not be sent", exception);
        }
        if (invoice.getDueDate().isBefore(LocalDate.now())) {
            invoice.setStatus(Invoice.InvoiceStatus.OVERDUE);
            if (previousStatus != Invoice.InvoiceStatus.OVERDUE) {
                invoice.getClient().setLatePaymentCount(invoice.getClient().getLatePaymentCount() + 1);
            }
        } else {
            invoice.setStatus(Invoice.InvoiceStatus.SENT);
        }
        auditLogService.record(
                "INVOICE_SENT", actor, "Invoice", invoice.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(invoice, false, null);
    }

    @Transactional
    public InvoiceResponse cancel(String email, Long id, String ipAddress) {
        User actor = getActor(email);
        Invoice invoice = getInvoice(actor.getOrganization().getId(), id);
        if (invoice.getStatus() == Invoice.InvoiceStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Paid invoices cannot be cancelled");
        }
        invoice.setStatus(Invoice.InvoiceStatus.CANCELLED);
        auditLogService.record(
                "INVOICE_CANCELLED", actor, "Invoice", invoice.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(invoice, false, null);
    }

    @Transactional(readOnly = true)
    public byte[] pdf(String email, Long id) {
        User actor = getActor(email);
        return invoicePdfService.generate(getInvoice(actor.getOrganization().getId(), id));
    }

    @Scheduled(cron = "${app.invoice.overdue-scan-cron:0 10 0 * * *}")
    @Transactional
    public void markOverdueInvoices() {
        List<Invoice> overdue = invoiceRepository.findAllByStatusAndDueDateBefore(
                Invoice.InvoiceStatus.SENT, LocalDate.now());
        for (Invoice invoice : overdue) {
            invoice.setStatus(Invoice.InvoiceStatus.OVERDUE);
            invoice.getClient().setLatePaymentCount(invoice.getClient().getLatePaymentCount() + 1);
        }
    }

    private Invoice invoiceFromCalculation(
            User actor,
            BillingCalculationService.Calculation calculation,
            String invoiceNumber,
            LocalDate issueDate,
            LocalDate dueDate,
            String notes) {
        Invoice invoice = Invoice.create(
                actor.getOrganization(), calculation.client(), invoiceNumber, issueDate, dueDate);
        applyCalculation(invoice, calculation);
        invoice.setNotes(normalize(notes));
        return invoice;
    }

    private void applyCalculation(Invoice invoice, BillingCalculationService.Calculation calculation) {
        invoice.setSubtotal(calculation.subtotal());
        invoice.setDiscountTotal(calculation.discountTotal());
        invoice.setDiscountLabel(calculation.discountLabel());
        invoice.setTaxTotal(calculation.taxTotal());
        invoice.setTaxLabel(calculation.taxLabel());
        invoice.setTaxRate(calculation.taxRate());
        invoice.setGrandTotal(calculation.grandTotal());
        invoice.getItems().clear();
        for (BillingCalculationService.CalculatedLine line : calculation.lines()) {
            invoice.getItems().add(InvoiceItem.create(
                    invoice, line.pricingItem(), line.description(), line.quantity(), line.unitPrice()));
        }
    }

    private InvoiceResponse response(Invoice invoice, boolean duplicateWarning, String matchingInvoiceNumber) {
        List<LineItemResponse> items = invoice.getItems().stream()
                .map(item -> new LineItemResponse(
                        item.getId(),
                        item.getPricingItem() == null ? null : item.getPricingItem().getId(),
                        item.getDescription(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getLineTotal()))
                .toList();
        BigDecimal amountDue = invoice.getGrandTotal().subtract(invoice.getAmountPaid()).max(BigDecimal.ZERO);
        return new InvoiceResponse(
                invoice.getId(), invoice.getInvoiceNumber(), invoice.getClient().getId(), invoice.getClient().getName(),
                invoice.getIssueDate(), invoice.getDueDate(), invoice.getStatus(), invoice.getSubtotal(),
                invoice.getDiscountLabel(), invoice.getDiscountTotal(), invoice.getTaxLabel(), invoice.getTaxRate(),
                invoice.getTaxTotal(), invoice.getGrandTotal(), invoice.getAmountPaid(), amountDue, invoice.getNotes(),
                items, duplicateWarning, matchingInvoiceNumber);
    }

    private Invoice getInvoice(Long organizationId, Long invoiceId) {
        return invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private String nextInvoiceNumber(User actor) {
        return "INV-" + actor.getOrganization().getId() + "-"
                + LocalDate.now().toString().replace("-", "") + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private void validateDates(LocalDate issueDate, LocalDate dueDate) {
        if (dueDate.isBefore(issueDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invoice due date cannot be before its issue date");
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
