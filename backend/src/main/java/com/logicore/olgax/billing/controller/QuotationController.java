package com.logicore.olgax.billing.controller;

import com.logicore.olgax.billing.dto.InvoiceResponse;
import com.logicore.olgax.billing.dto.QuotationRequest;
import com.logicore.olgax.billing.dto.QuotationResponse;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.service.QuotationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Provides the quotation controller controller for the Billing module.
 *
 * @author Olgax development team
 */
@RestController
@RequestMapping("/api/quotations")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class QuotationController {

    private final QuotationService quotationService;

    public QuotationController(QuotationService quotationService) {
        this.quotationService = quotationService;
    }

    @GetMapping
    public List<QuotationResponse> list(
            Authentication authentication,
            @RequestParam(required = false) Quotation.QuotationStatus status) {
        return quotationService.list(authentication.getName(), status);
    }

    @GetMapping("/{id}")
    public QuotationResponse get(Authentication authentication, @PathVariable Long id) {
        return quotationService.get(authentication.getName(), id);
    }

    @PostMapping
    public ResponseEntity<QuotationResponse> create(
            Authentication authentication,
            @Valid @RequestBody QuotationRequest request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                quotationService.create(authentication.getName(), request, servletRequest.getRemoteAddr()));
    }

    @PostMapping("/{id}/convert")
    public InvoiceResponse convert(
            Authentication authentication,
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean overrideDuplicate,
            HttpServletRequest servletRequest) {
        return quotationService.convertToInvoice(
                authentication.getName(), id, overrideDuplicate, servletRequest.getRemoteAddr());
    }

    @PutMapping("/{id}")
    public QuotationResponse update(Authentication authentication, @PathVariable Long id,
                                    @Valid @RequestBody QuotationRequest request, HttpServletRequest servlet) {
        return quotationService.update(authentication.getName(), id, request, servlet.getRemoteAddr());
    }

    @PostMapping("/{id}/status")
    public QuotationResponse status(Authentication authentication, @PathVariable Long id,
                                    @Valid @RequestBody StatusRequest request, HttpServletRequest servlet) {
        return quotationService.transition(authentication.getName(), id, request.status(),
                request.evidence(), servlet.getRemoteAddr());
    }

    @PostMapping("/{id}/send")
    public QuotationResponse send(Authentication authentication, @PathVariable Long id, HttpServletRequest servlet) {
        return quotationService.transition(authentication.getName(), id, Quotation.QuotationStatus.SENT,
                null, servlet.getRemoteAddr());
    }

    @PostMapping("/{id}/accept")
    public QuotationResponse accept(Authentication authentication, @PathVariable Long id,
                                    @RequestBody(required = false) StatusRequest request, HttpServletRequest servlet) {
        String evidence = request == null ? "Accepted by authorized organization user" : request.evidence();
        return quotationService.transition(authentication.getName(), id, Quotation.QuotationStatus.ACCEPTED,
                evidence, servlet.getRemoteAddr());
    }

    @PostMapping("/{id}/reject")
    public QuotationResponse reject(Authentication authentication, @PathVariable Long id,
                                    @RequestBody(required = false) StatusRequest request, HttpServletRequest servlet) {
        String evidence = request == null ? "Rejected by authorized organization user" : request.evidence();
        return quotationService.transition(authentication.getName(), id, Quotation.QuotationStatus.REJECTED,
                evidence, servlet.getRemoteAddr());
    }

    @DeleteMapping("/{id}")
    public void discard(Authentication authentication, @PathVariable Long id, HttpServletRequest servlet) {
        quotationService.discard(authentication.getName(), id, servlet.getRemoteAddr());
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(Authentication authentication, @PathVariable Long id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("quotation-" + id + ".pdf").build().toString())
                .body(quotationService.pdf(authentication.getName(), id));
    }

    public record StatusRequest(@NotNull Quotation.QuotationStatus status, @Size(max = 500) String evidence) {}
}
