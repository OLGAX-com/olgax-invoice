package com.logicore.olgax.billing.controller;

import com.logicore.olgax.billing.dto.InvoiceResponse;
import com.logicore.olgax.billing.dto.QuotationRequest;
import com.logicore.olgax.billing.dto.QuotationResponse;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.service.QuotationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/quotations")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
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
}
