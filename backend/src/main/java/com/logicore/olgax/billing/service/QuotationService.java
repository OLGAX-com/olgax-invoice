package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.dto.LineItemResponse;
import com.logicore.olgax.billing.dto.InvoiceResponse;
import com.logicore.olgax.billing.dto.QuotationRequest;
import com.logicore.olgax.billing.dto.QuotationResponse;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.entity.QuotationItem;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.repository.QuotationRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.intelligence.entity.NotificationAlert;
import com.logicore.olgax.intelligence.service.NotificationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Provides the quotation service service for the Billing module.
 *
 * @author Olgax development team
 */
@Service
public class QuotationService {

    private final UserRepository userRepository;
    private final QuotationRepository quotationRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingCalculationService billingCalculationService;
    private final InvoiceService invoiceService;
    private final InvoicePdfService pdfs;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

/**
 * Executes the quotation service operation for this service.
 * @param userRepository input supplied for the operation
 * @param quotationRepository input supplied for the operation
 * @param invoiceRepository input supplied for the operation
 * @param billingCalculationService input supplied for the operation
 * @param invoiceService input supplied for the operation
 * @param pdfs input supplied for the operation
 * @param auditLogService input supplied for the operation
 */
    @Autowired
    public QuotationService(
            UserRepository userRepository,
            QuotationRepository quotationRepository,
            InvoiceRepository invoiceRepository,
            BillingCalculationService billingCalculationService,
            InvoiceService invoiceService, InvoicePdfService pdfs,
            AuditLogService auditLogService,
            NotificationService notificationService) {
        this.userRepository = userRepository;
        this.quotationRepository = quotationRepository;
        this.invoiceRepository = invoiceRepository;
        this.billingCalculationService = billingCalculationService;
        this.invoiceService = invoiceService;
        this.pdfs = pdfs;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
    }

    public QuotationService(
            UserRepository userRepository,
            QuotationRepository quotationRepository,
            InvoiceRepository invoiceRepository,
            BillingCalculationService billingCalculationService,
            InvoiceService invoiceService, InvoicePdfService pdfs,
            AuditLogService auditLogService) {
        this(userRepository, quotationRepository, invoiceRepository, billingCalculationService,
                invoiceService, pdfs, auditLogService, null);
    }

/**
 * Executes the list operation for this service.
 * @param email input supplied for the operation
 * @param status input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<QuotationResponse> list(String email, Quotation.QuotationStatus status) {
        User actor = getActor(email);
        return quotationRepository.findOrganizationQuotations(
                        actor.getOrganization().getId(), status,
                        PageRequest.of(0, 200, Sort.by(Sort.Direction.DESC, "issueDate")))
                .getContent().stream().map(this::response).toList();
    }

/**
 * Executes the get operation for this service.
 * @param email input supplied for the operation
 * @param id input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public QuotationResponse get(String email, Long id) {
        User actor = getActor(email);
        return response(getQuotation(actor.getOrganization().getId(), id));
    }

/**
 * Executes the create operation for this service.
 * @param email input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public QuotationResponse create(String email, QuotationRequest request, String ipAddress) {
        User actor = getActor(email);
        LocalDate issueDate = request.issueDate() == null ? LocalDate.now() : request.issueDate();
        if (request.validUntil() != null && request.validUntil().isBefore(issueDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quotation validity cannot end before its issue date");
        }
        BillingCalculationService.Calculation calculation = billingCalculationService.calculate(
                actor.getOrganization(), request.clientId(), request.items(),
                request.discountId(), request.taxId(), issueDate, false);
        Quotation quotation = Quotation.create(
                actor.getOrganization(), calculation.client(), nextQuotationNumber(actor),
                issueDate, request.validUntil());
        applyCalculation(quotation, request, calculation);
        Quotation saved = quotationRepository.save(quotation);
        auditLogService.record(
                "QUOTATION_CREATED", actor, "Quotation", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(saved);
    }

/**
 * Executes the update operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public QuotationResponse update(String identity, Long id, QuotationRequest request, String ipAddress) {
        User actor = getActor(identity);
        Quotation quotation = lock(actor, id);
        if (quotation.getStatus() != Quotation.QuotationStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft quotations can be edited");
        }
        LocalDate issueDate = request.issueDate() == null ? quotation.getIssueDate() : request.issueDate();
        if (request.validUntil() != null && request.validUntil().isBefore(issueDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quotation validity cannot end before its issue date");
        }
        var calculation = billingCalculationService.calculate(actor.getOrganization(), request.clientId(),
                request.items(), request.discountId(), request.taxId(), issueDate, false);
        quotation.setClient(calculation.client());
        quotation.setIssueDate(issueDate);
        quotation.setValidUntil(request.validUntil());
        applyCalculation(quotation, request, calculation);
        auditLogService.record("QUOTATION_UPDATED", actor, "Quotation", id.toString(), ipAddress, null, null, "SUCCESS");
        return response(quotation);
    }

/**
 * Executes the pdf operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public byte[] pdf(String identity, Long id) {
        User actor = getActor(identity);
        return pdfs.generateQuotation(getQuotation(actor.getOrganization().getId(), id));
    }

/**
 * Executes the discard operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @param ipAddress input supplied for the operation
 */
    @Transactional
    public void discard(String identity, Long id, String ipAddress) {
        User actor = getActor(identity);
        Quotation quotation = lock(actor, id);
        if (quotation.getStatus() != Quotation.QuotationStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft quotations can be discarded");
        }
        quotationRepository.delete(quotation);
        auditLogService.record("QUOTATION_DISCARDED", actor, "Quotation", id.toString(),
                ipAddress, null, null, "SUCCESS");
    }

/**
 * Executes the transition operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @param next input supplied for the operation
 * @param evidence input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public QuotationResponse transition(String identity, Long id, Quotation.QuotationStatus next, String evidence,
                                        String ipAddress) {
        User actor = getActor(identity);
        Quotation quotation = lock(actor, id);
        if (quotation.getStatus() == next) {
            return response(quotation);
        }
        if (expired(quotation)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This quotation has expired");
        }
        boolean share = next == Quotation.QuotationStatus.SENT && quotation.getStatus() == Quotation.QuotationStatus.DRAFT;
        boolean clientDecision = (next == Quotation.QuotationStatus.ACCEPTED || next == Quotation.QuotationStatus.REJECTED)
                && quotation.getStatus() == Quotation.QuotationStatus.SENT;
        if (!share && !clientDecision) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This quotation cannot move to the requested status");
        }
        if (next == Quotation.QuotationStatus.ACCEPTED) {
            if (evidence == null || evidence.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Record how and by whom the quotation was accepted");
            }
            quotation.setAcceptedAt(LocalDateTime.now(ZoneOffset.UTC));
            quotation.setAcceptedByUserId(actor.getId());
            quotation.setAcceptanceEvidence(evidence.strip());
        }
        quotation.setStatus(next);
        if (next == Quotation.QuotationStatus.SENT && notificationService != null) {
            notificationService.createClientNotification(
                    quotation.getClient().getPortalUser(), quotation.getClient(), null,
                    NotificationAlert.AlertType.QUOTATION_SENT, "New quotation",
                    "New quotation " + quotation.getQuotationNumber() + " sent for review.");
        }
        auditLogService.record("QUOTATION_" + next.name(), actor, "Quotation", id.toString(),
                ipAddress, null, null, "SUCCESS");
        return response(quotation);
    }

    @Transactional
    public QuotationResponse sendQuotation(String identity, Long id, String ipAddress) {
        return transition(identity, id, Quotation.QuotationStatus.SENT, null, ipAddress);
    }

    private void applyCalculation(Quotation quotation, QuotationRequest request,
                                  BillingCalculationService.Calculation calculation) {
        quotation.setSubtotal(calculation.subtotal());
        quotation.setDiscountTotal(calculation.discountTotal());
        quotation.setDiscountLabel(calculation.discountLabel());
        quotation.setTaxTotal(calculation.taxTotal());
        quotation.setTaxLabel(calculation.taxLabel());
        quotation.setTaxRate(calculation.taxRate());
        quotation.setGrandTotal(calculation.grandTotal());
        quotation.setSelectedDiscountId(request.discountId());
        quotation.setSelectedTaxId(request.taxId());
        quotation.setNotes(normalize(request.notes()));
        quotation.getItems().clear();
        for (BillingCalculationService.CalculatedLine line : calculation.lines()) {
            quotation.getItems().add(QuotationItem.create(
                    quotation, line.pricingItem(), line.description(), line.quantity(), line.unitPrice()));
        }
    }

/**
 * Executes the convert to invoice operation for this service.
 * @param email input supplied for the operation
 * @param quotationId input supplied for the operation
 * @param overrideDuplicate input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public InvoiceResponse convertToInvoice(
            String email, Long quotationId, boolean overrideDuplicate, String ipAddress) {
        User actor = getActor(email);
        Quotation quotation = lock(actor, quotationId);
        if (quotation.getStatus() == Quotation.QuotationStatus.CONVERTED) {
            return invoiceRepository.findByQuotationIdAndOrganizationId(
                            quotationId, actor.getOrganization().getId())
                    .map(invoice -> invoiceService.response(invoice, false, null))
                    .orElseThrow(() -> new IllegalStateException("Converted quotation has no linked invoice"));
        }
        if (quotation.getStatus() != Quotation.QuotationStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only accepted quotations can be converted");
        }
        if (expired(quotation)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Expired quotations cannot be converted");
        }
        InvoiceResponse result = invoiceService.createFromQuotation(email, quotation, overrideDuplicate, ipAddress);
        if (result.id() != null) {
            quotation.setStatus(Quotation.QuotationStatus.CONVERTED);
            auditLogService.record(
                    "QUOTATION_CONVERTED", actor, "Quotation", quotation.getId().toString(),
                    ipAddress, null, null, "SUCCESS");
        }
        return result;
    }

    private QuotationResponse response(Quotation quotation) {
        List<LineItemResponse> items = quotation.getItems().stream()
                .map(item -> new LineItemResponse(
                        item.getId(),
                        item.getPricingItem() == null ? null : item.getPricingItem().getId(),
                        item.getDescription(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getLineTotal()))
                .toList();
        return new QuotationResponse(
                quotation.getId(), quotation.getQuotationNumber(), quotation.getClient().getId(),
                quotation.getClient().getName(), quotation.getIssueDate(), quotation.getValidUntil(),
                quotation.getStatus(), quotation.getSubtotal(), quotation.getDiscountLabel(),
                quotation.getDiscountTotal(), quotation.getTaxLabel(), quotation.getTaxRate(),
                quotation.getTaxTotal(), quotation.getGrandTotal(), quotation.getNotes(), items,
                quotation.getSelectedDiscountId(), quotation.getSelectedTaxId(), expired(quotation),
                quotation.getAcceptedAt(), quotation.getAcceptanceEvidence(), quotation.getCurrency());
    }

    private boolean expired(Quotation quotation) {
        String timezone = quotation.getOrganization().getTimezone();
        ZoneId zone = timezone == null || timezone.isBlank() ? ZoneOffset.UTC : ZoneId.of(timezone);
        return quotation.getValidUntil() != null && quotation.getValidUntil().isBefore(LocalDate.now(zone));
    }

    private Quotation lock(User actor, Long id) {
        return quotationRepository.lockByIdAndOrganizationId(id, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Quotation", "id", id));
    }

    private Quotation getQuotation(Long organizationId, Long quotationId) {
        return quotationRepository.findByIdAndOrganizationId(quotationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation", "id", quotationId));
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private String nextQuotationNumber(User actor) {
        return "QUO-" + actor.getOrganization().getId() + "-"
                + LocalDate.now().toString().replace("-", "") + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
