package com.logicore.olgax.billing.controller;

import com.logicore.olgax.billing.dto.InvoiceRequest;
import com.logicore.olgax.billing.dto.InvoiceResponse;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.service.InvoiceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/invoices")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
/** Exposes REST operations for Invoice billing resources. */
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    public List<InvoiceResponse> list(
            Authentication authentication,
            @RequestParam(required = false) Invoice.InvoiceStatus status,
            @RequestParam(required = false) Long clientId) {
        return invoiceService.list(authentication.getName(), status, clientId);
    }

    @GetMapping("/{id}")
    public InvoiceResponse get(Authentication authentication, @PathVariable Long id) {
        return invoiceService.get(authentication.getName(), id);
    }

    @GetMapping("/page")
    public InvoicePage page(Authentication authentication,
                            @RequestParam(required = false) Invoice.InvoiceStatus status,
                            @RequestParam(required = false) String search,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "25") int size) {
        Page<InvoiceResponse> results = invoiceService.page(authentication.getName(), status, search, page, size);
        return new InvoicePage(results.getContent(), results.getTotalPages(), results.getTotalElements());
    }

/** Exposes REST operations for InvoicePage billing resources. */
    public record InvoicePage(List<InvoiceResponse> content, int totalPages, long totalElements) {}

    @PostMapping
    public InvoiceResponse create(
            Authentication authentication,
            @Valid @RequestBody InvoiceRequest request,
            HttpServletRequest servletRequest) {
        return invoiceService.create(authentication.getName(), request, servletRequest.getRemoteAddr());
    }

    @PutMapping("/{id}")
    public InvoiceResponse update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody InvoiceRequest request,
            HttpServletRequest servletRequest) {
        return invoiceService.update(authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @DeleteMapping("/{id}")
    public InvoiceResponse cancel(
            Authentication authentication, @PathVariable Long id,
            @RequestParam(required = false) String reason, HttpServletRequest servletRequest) {
        return invoiceService.cancel(authentication.getName(), id, reason, servletRequest.getRemoteAddr());
    }

    @PostMapping("/{id}/issue")
    public InvoiceResponse issue(
            Authentication authentication, @PathVariable Long id, HttpServletRequest servletRequest) {
        return invoiceService.issue(authentication.getName(), id, servletRequest.getRemoteAddr());
    }

    @PostMapping("/{id}/send")
    public InvoiceResponse send(
            Authentication authentication, @PathVariable Long id, HttpServletRequest servletRequest) {
        return invoiceService.send(authentication.getName(), id, servletRequest.getRemoteAddr());
    }

    @PostMapping("/{id}/publish")
    public InvoiceResponse publish(
            Authentication authentication, @PathVariable Long id, HttpServletRequest servletRequest) {
        return invoiceService.publish(authentication.getName(), id, servletRequest.getRemoteAddr());
    }

    @PostMapping("/{id}/record-delivery")
    public InvoiceResponse recordDelivery(
            Authentication authentication, @PathVariable Long id, HttpServletRequest servletRequest) {
        return invoiceService.recordDelivery(authentication.getName(), id, servletRequest.getRemoteAddr());
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(Authentication authentication, @PathVariable Long id) {
        byte[] content = invoiceService.pdf(authentication.getName(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("invoice-" + id + ".pdf").build().toString())
                .body(content);
    }
}
