package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.intelligence.entity.NotificationAlert;
import com.logicore.olgax.intelligence.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.dto.InvoiceRequest;
import com.logicore.olgax.billing.dto.InvoiceResponse;
import com.logicore.olgax.billing.dto.LineItemResponse;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.InvoiceItem;
import com.logicore.olgax.billing.entity.InvoiceIssueSnapshot;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.entity.QuotationItem;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Provides the invoice service service for the Billing module.
 *
 * @author Olgax development team
 */
@Service
public class InvoiceService {

    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingCalculationService billingCalculationService;
    private final DuplicateDetector duplicateDetector;
    private final InvoicePdfService invoicePdfService;
    private final InvoiceDeliveryService delivery;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final int paymentTermsDays;

/**
 * Executes the invoice service operation for this service.
 */
    @Autowired
    public InvoiceService(
            UserRepository userRepository,
            InvoiceRepository invoiceRepository,
            BillingCalculationService billingCalculationService,
            DuplicateDetector duplicateDetector,
            InvoicePdfService invoicePdfService,
            InvoiceDeliveryService delivery,
            AuditLogService auditLogService,
            NotificationService notificationService,
            @Value("${app.invoice.payment-terms-days:30}") int paymentTermsDays) {
        this.userRepository = userRepository;
        this.invoiceRepository = invoiceRepository;
        this.billingCalculationService = billingCalculationService;
        this.duplicateDetector = duplicateDetector;
        this.invoicePdfService = invoicePdfService;
        this.delivery = delivery;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        if (paymentTermsDays < 1 || paymentTermsDays > 365) {
            throw new IllegalArgumentException("Invoice payment terms must be between 1 and 365 days");
        }
        this.paymentTermsDays = paymentTermsDays;
    }

    public InvoiceService(
            UserRepository userRepository,
            InvoiceRepository invoiceRepository,
            BillingCalculationService billingCalculationService,
            DuplicateDetector duplicateDetector,
            InvoicePdfService invoicePdfService,
            InvoiceDeliveryService delivery,
            AuditLogService auditLogService,
            int paymentTermsDays) {
        this(userRepository, invoiceRepository, billingCalculationService, duplicateDetector,
                invoicePdfService, delivery, auditLogService, null, paymentTermsDays);
    }

/**
 * Executes the list operation for this service.
 * @param email input supplied for the operation
 * @param status input supplied for the operation
 * @param clientId input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<InvoiceResponse> list(String email, Invoice.InvoiceStatus status, Long clientId) {
        Long organizationId = getActor(email).getOrganization().getId();
        return invoiceRepository.findOrganizationInvoices(
                        organizationId, status, clientId, null, PageRequest.of(
                                0, 200, Sort.by(Sort.Direction.DESC, "issueDate")))
                .getContent().stream().map(invoice -> response(invoice, false, null)).toList();
    }

/**
 * Executes the page operation for this service.
 * @param identity input supplied for the operation
 * @param status input supplied for the operation
 * @param search input supplied for the operation
 * @param page input supplied for the operation
 * @param size input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public Page<InvoiceResponse> page(String identity, Invoice.InvoiceStatus status, String search, int page, int size) {
        var actor = getActor(identity);
        String keyword = search == null || search.isBlank() ? null : "%" + search.strip().toLowerCase(Locale.ROOT) + "%";
        return invoiceRepository.findOrganizationInvoices(actor.getOrganization().getId(), status, null, keyword,
                        PageRequest.of(Math.max(0, page), Math.max(1, Math.min(100, size))))
                .map(invoice -> response(invoice, false, null));
    }

/**
 * Executes the get operation for this service.
 * @param email input supplied for the operation
 * @param id input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public InvoiceResponse get(String email, Long id) {
        User actor = getActor(email);
        return response(getInvoice(actor.getOrganization().getId(), id), false, null);
    }

/**
 * Executes the create operation for this service.
 * @param email input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public InvoiceResponse create(String email, InvoiceRequest request, String ipAddress) {
        User actor = getActor(email);
        LocalDate issueDate = request.issueDate() == null ? LocalDate.now() : request.issueDate();
        validateDates(issueDate, request.dueDate());
        BillingCalculationService.Calculation calculation = billingCalculationService.calculate(
                actor.getOrganization(), request.clientId(), request.items(),
                request.discountId(), request.taxId(), issueDate, false);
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
        invoice.setSelectedDiscountId(request.discountId());
        invoice.setSelectedTaxId(request.taxId());
        invoice.setHashSignature(duplicate.hashSignature());
        Invoice saved = invoiceRepository.save(invoice);
        auditLogService.record(
                "INVOICE_CREATED", actor, "Invoice", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(saved, false, duplicate.found() ? duplicate.invoice().getInvoiceNumber() : null);
    }

/**
 * Executes the update operation for this service.
 * @param email input supplied for the operation
 * @param id input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public InvoiceResponse update(String email, Long id, InvoiceRequest request, String ipAddress) {
        User actor = getActor(email);
        Invoice invoice = lockInvoice(actor.getOrganization().getId(), id);
        if (invoice.getStatus() != Invoice.InvoiceStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft invoices can be edited");
        }
        LocalDate issueDate = request.issueDate() == null ? invoice.getIssueDate() : request.issueDate();
        validateDates(issueDate, request.dueDate());
        BillingCalculationService.Calculation calculation = billingCalculationService.calculate(
                actor.getOrganization(), request.clientId(), request.items(),
                request.discountId(), request.taxId(), issueDate, false);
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
        invoice.setSelectedDiscountId(request.discountId());
        invoice.setSelectedTaxId(request.taxId());
        invoice.setIssueDate(issueDate);
        invoice.setDueDate(request.dueDate());
        invoice.setNotes(normalize(request.notes()));
        invoice.setHashSignature(duplicate.hashSignature());
        auditLogService.record(
                "INVOICE_UPDATED", actor, "Invoice", invoice.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(invoice, false, duplicate.found() ? duplicate.invoice().getInvoiceNumber() : null);
    }

/**
 * Executes the create from quotation operation for this service.
 * @param email input supplied for the operation
 * @param quotation input supplied for the operation
 * @param overrideDuplicate input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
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
        invoice.setDraftCurrency(quotation.getCurrency());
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

/**
 * Executes the issue operation for this service.
 * @param email input supplied for the operation
 * @param id input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public InvoiceResponse issue(String email, Long id, String ipAddress) {
        User actor = getActor(email);
        Invoice invoice = lockInvoice(actor.getOrganization().getId(), id);
        if (invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A cancelled invoice cannot be issued");
        }
        if (invoice.getStatus() == Invoice.InvoiceStatus.DRAFT) {
            var today = LocalDate.now(invoiceZone(invoice));
            validateDates(today, invoice.getDueDate());
            invoice.setIssueDate(today);
            invoice.setIssuedAt(LocalDateTime.now(ZoneOffset.UTC));
            invoice.setIssueSnapshot(InvoiceIssueSnapshot.capture(invoice));
            invoice.setStatus(invoice.outstanding().signum() == 0
                    ? Invoice.InvoiceStatus.PAID : Invoice.InvoiceStatus.SENT);
            auditLogService.record("INVOICE_ISSUED", actor, "Invoice", invoice.getId().toString(),
                    ipAddress, null, null, "SUCCESS");
            if (notificationService != null && invoice.getClient().getPortalUser() != null) {
                notificationService.createClientNotification(invoice.getClient().getPortalUser(),
                        invoice.getClient(), invoice, NotificationAlert.AlertType.INVOICE_SENT,
                        "New invoice",
                        "New invoice " + invoice.getInvoiceNumber() + " for " + invoice.getGrandTotal()
                                + " has been issued.");
            }
        }
        return response(invoice, false, null);
    }

/**
 * Executes the publish operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public InvoiceResponse publish(String identity, Long id, String ipAddress) {
        User actor = getActor(identity);
        Invoice invoice = lockInvoice(actor.getOrganization().getId(), id);
        if (invoice.getIssuedAt() == null || invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an active issued invoice can be published");
        }
        if (invoice.getPublishedAt() == null) {
            invoice.setPublishedAt(LocalDateTime.now(ZoneOffset.UTC));
            auditLogService.record("INVOICE_PUBLISHED", actor, "Invoice", invoice.getId().toString(),
                    ipAddress, null, null, "SUCCESS");
        }
        return response(invoice, false, null);
    }

/**
 * Executes the send operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public InvoiceResponse send(String identity, Long id, String ipAddress) {
        User actor = getActor(identity);
        if (invoiceRepository.findByIdAndOrganizationId(id, actor.getOrganization().getId())
                .filter(invoice -> invoice.getIssuedAt() == null).isPresent()) {
            issue(identity, id, ipAddress);
        }
        Invoice invoice = lockInvoice(actor.getOrganization().getId(), id);
        requireIssuedForDelivery(invoice);
        String recipient = invoice.getClient().getEmail();
        if (recipient == null || recipient.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The client does not have an email address");
        }
        delivery.queue(invoice, recipient);
        auditLogService.record("INVOICE_EMAIL_QUEUED", actor, "Invoice", id.toString(),
                ipAddress, null, null, "SUCCESS");
        return response(invoice, false, null);
    }

/**
 * Executes the record delivery operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public InvoiceResponse recordDelivery(String identity, Long id, String ipAddress) {
        User actor = getActor(identity);
        Invoice invoice = lockInvoice(actor.getOrganization().getId(), id);
        requireIssuedForDelivery(invoice);
        delivery.recordManualDelivery(invoice);
        auditLogService.record("INVOICE_DELIVERED_MANUALLY", actor, "Invoice", id.toString(),
                ipAddress, null, null, "SUCCESS");
        return response(invoice, false, null);
    }

    private void requireIssuedForDelivery(Invoice invoice) {
        if (invoice.getIssuedAt() == null || invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an active issued invoice can be delivered");
        }
    }

/**
 * Executes the cancel operation for this service.
 * @param email input supplied for the operation
 * @param id input supplied for the operation
 * @param reason input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public InvoiceResponse cancel(String email, Long id, String reason, String ipAddress) {
        User actor = getActor(email);
        Invoice invoice = lockInvoice(actor.getOrganization().getId(), id);
        if (invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED) {
            return response(invoice, false, null);
        }
        if (invoice.getAmountPaid().signum() > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Resolve the allocated payments before voiding");
        }
        if (invoice.getStatus() != Invoice.InvoiceStatus.DRAFT && (reason == null || reason.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A reason is required to void an issued invoice");
        }
        if (reason != null && reason.strip().length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use 500 characters or fewer for the reason");
        }
        invoice.setVoidedAt(LocalDateTime.now(ZoneOffset.UTC));
        invoice.setVoidReason(reason == null ? null : reason.strip());
        invoice.setStatus(Invoice.InvoiceStatus.CANCELLED);
        auditLogService.record(
                "INVOICE_CANCELLED", actor, "Invoice", invoice.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(invoice, false, null);
    }

/**
 * Executes the pdf operation for this service.
 * @param email input supplied for the operation
 * @param id input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public byte[] pdf(String email, Long id) {
        User actor = getActor(email);
        return invoicePdfService.generate(getInvoice(actor.getOrganization().getId(), id));
    }

/**
 * Executes the mark overdue invoices operation for this service.
 */
    @Scheduled(cron = "${app.invoice.overdue-scan-cron:0 10 0 * * *}")
    @Transactional
    public void markOverdueInvoices() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        java.util.LinkedHashMap<Long, Invoice> overdue = new java.util.LinkedHashMap<>();
        invoiceRepository.findAllByStatusAndDueDateBefore(
                Invoice.InvoiceStatus.SENT, today).forEach(invoice -> overdue.put(invoice.getId(), invoice));
        invoiceRepository.findAllByStatusAndDueDateBefore(
                Invoice.InvoiceStatus.PARTIALLY_PAID, today).forEach(invoice -> overdue.put(invoice.getId(), invoice));
        for (Invoice invoice : overdue.values()) {
            Invoice locked = lockInvoice(invoice.getOrganization().getId(), invoice.getId());
            if ((locked.getStatus() == Invoice.InvoiceStatus.SENT
                    || locked.getStatus() == Invoice.InvoiceStatus.PARTIALLY_PAID)
                    && locked.outstanding().signum() > 0
                    && locked.getDueDate().isBefore(today)) {
                locked.setOverdue(true);
                locked.getClient().setLatePaymentCount(locked.getClient().getLatePaymentCount() + 1);
            }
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

    InvoiceResponse response(Invoice invoice, boolean duplicateWarning, String matchingInvoiceNumber) {
        List<LineItemResponse> items = invoice.getItems().stream()
                .map(item -> new LineItemResponse(
                        item.getId(),
                        item.getPricingItem() == null ? null : item.getPricingItem().getId(),
                        item.getDescription(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getLineTotal()))
                .toList();
        return new InvoiceResponse(
                invoice.getId(), invoice.getInvoiceNumber(), invoice.getClient().getId(), invoice.documentDetails().getBilledName(),
                invoice.getIssueDate(), invoice.getDueDate(), invoice.getStatus(), invoice.getSubtotal(),
                invoice.getDiscountLabel(), invoice.getDiscountTotal(), invoice.getTaxLabel(), invoice.getTaxRate(),
                invoice.getTaxTotal(), invoice.getGrandTotal(), invoice.getAmountPaid(), invoice.outstanding(), invoice.getNotes(),
                items, duplicateWarning, matchingInvoiceNumber, isOverdue(invoice),
                invoice.documentDetails().getIssuedCurrency(), invoice.isVisibleInPortal(),
                invoice.getSelectedDiscountId(), invoice.getSelectedTaxId(), delivery.latestStatus(invoice));
    }

    private Invoice getInvoice(Long organizationId, Long invoiceId) {
        return invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));
    }

    private Invoice lockInvoice(Long organizationId, Long invoiceId) {
        return invoiceRepository.findForPaymentByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));
    }

    private boolean isOverdue(Invoice invoice) {
        return invoice.getStatus() != Invoice.InvoiceStatus.DRAFT
                && invoice.getStatus() != Invoice.InvoiceStatus.CANCELLED
                && invoice.outstanding().signum() > 0
                && invoice.getDueDate().isBefore(LocalDate.now(invoiceZone(invoice)));
    }

    private ZoneId invoiceZone(Invoice invoice) {
        String timezone = invoice.getOrganization().getTimezone();
        return timezone == null || timezone.isBlank() ? ZoneOffset.UTC : ZoneId.of(timezone);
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
