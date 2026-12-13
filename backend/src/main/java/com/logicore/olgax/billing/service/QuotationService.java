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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class QuotationService {

    private final UserRepository userRepository;
    private final QuotationRepository quotationRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingCalculationService billingCalculationService;
    private final InvoiceService invoiceService;
    private final AuditLogService auditLogService;

    public QuotationService(
            UserRepository userRepository,
            QuotationRepository quotationRepository,
            InvoiceRepository invoiceRepository,
            BillingCalculationService billingCalculationService,
            InvoiceService invoiceService,
            AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.quotationRepository = quotationRepository;
        this.invoiceRepository = invoiceRepository;
        this.billingCalculationService = billingCalculationService;
        this.invoiceService = invoiceService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<QuotationResponse> list(String email, Quotation.QuotationStatus status) {
        User actor = getActor(email);
        return quotationRepository.findOrganizationQuotations(
                        actor.getOrganization().getId(), status,
                        PageRequest.of(0, 200, Sort.by(Sort.Direction.DESC, "issueDate")))
                .getContent().stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public QuotationResponse get(String email, Long id) {
        User actor = getActor(email);
        return response(getQuotation(actor.getOrganization().getId(), id));
    }

    @Transactional
    public QuotationResponse create(String email, QuotationRequest request, String ipAddress) {
        User actor = getActor(email);
        LocalDate issueDate = request.issueDate() == null ? LocalDate.now() : request.issueDate();
        if (request.validUntil() != null && request.validUntil().isBefore(issueDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quotation validity cannot end before its issue date");
        }
        BillingCalculationService.Calculation calculation = billingCalculationService.calculate(
                actor.getOrganization(), request.clientId(), request.items(),
                request.discountId(), request.taxId(), issueDate, request.applyEarlyPaymentDiscount());
        Quotation quotation = Quotation.create(
                actor.getOrganization(), calculation.client(), nextQuotationNumber(actor),
                issueDate, request.validUntil());
        quotation.setSubtotal(calculation.subtotal());
        quotation.setDiscountTotal(calculation.discountTotal());
        quotation.setDiscountLabel(calculation.discountLabel());
        quotation.setTaxTotal(calculation.taxTotal());
        quotation.setTaxLabel(calculation.taxLabel());
        quotation.setTaxRate(calculation.taxRate());
        quotation.setGrandTotal(calculation.grandTotal());
        quotation.setNotes(normalize(request.notes()));
        for (BillingCalculationService.CalculatedLine line : calculation.lines()) {
            quotation.getItems().add(QuotationItem.create(
                    quotation, line.pricingItem(), line.description(), line.quantity(), line.unitPrice()));
        }
        Quotation saved = quotationRepository.save(quotation);
        auditLogService.record(
                "QUOTATION_CREATED", actor, "Quotation", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(saved);
    }

    @Transactional
    public InvoiceResponse convertToInvoice(
            String email, Long quotationId, boolean overrideDuplicate, String ipAddress) {
        User actor = getActor(email);
        Quotation quotation = getQuotation(actor.getOrganization().getId(), quotationId);
        if (quotation.getStatus() == Quotation.QuotationStatus.CONVERTED) {
            return invoiceRepository.findByQuotationIdAndOrganizationId(
                            quotationId, actor.getOrganization().getId())
                    .map(invoice -> invoiceService.get(email, invoice.getId()))
                    .orElseThrow(() -> new IllegalStateException("Converted quotation has no linked invoice"));
        }
        if (quotation.getValidUntil() != null && quotation.getValidUntil().isBefore(LocalDate.now())) {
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
                quotation.getTaxTotal(), quotation.getGrandTotal(), quotation.getNotes(), items);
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
