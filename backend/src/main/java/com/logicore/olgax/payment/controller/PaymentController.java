package com.logicore.olgax.payment.controller;

import com.logicore.olgax.payment.dto.GatewayCheckoutRequest;
import com.logicore.olgax.payment.dto.GatewayCheckoutResponse;
import com.logicore.olgax.payment.dto.PaymentAnomalyResolutionRequest;
import com.logicore.olgax.payment.dto.PaymentResponse;
import com.logicore.olgax.payment.dto.RecordPaymentRequest;
import com.logicore.olgax.payment.dto.RefundRequest;
import com.logicore.olgax.payment.dto.WebhookPayload;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Provides the payment controller controller for the Payment module.
 *
 * @author Olgax development team
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<PaymentResponse> list(
            Authentication authentication,
            @RequestParam(required = false) Long invoiceId,
            @RequestParam(required = false) Payment.PaymentStatus status) {
        return paymentService.list(authentication.getName(), invoiceId, status);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PaymentResponse record(
            Authentication authentication,
            @Valid @RequestBody RecordPaymentRequest request,
            HttpServletRequest servletRequest) {
        return paymentService.record(
                authentication.getName(), request, servletRequest.getRemoteAddr());
    }

    @PostMapping("/{id}/refund")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PaymentResponse refund(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody RefundRequest request,
            HttpServletRequest servletRequest) {
        return paymentService.refund(
                authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @GetMapping("/anomalies")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<PaymentResponse> anomalies(Authentication authentication) {
        return paymentService.anomalies(authentication.getName());
    }

    @PostMapping("/anomalies/{id}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PaymentResponse resolveAnomaly(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody PaymentAnomalyResolutionRequest request,
            HttpServletRequest servletRequest) {
        return paymentService.resolveAnomaly(
                authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @PostMapping("/checkout")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public GatewayCheckoutResponse checkout(
            Authentication authentication,
            @Valid @RequestBody GatewayCheckoutRequest request) {
        return paymentService.checkout(authentication.getName(), request);
    }

    @PostMapping("/demo/webhook")
    public PaymentResponse demoWebhook(@Valid @RequestBody WebhookPayload payload) {
        return paymentService.webhook(payload);
    }

    @GetMapping("/{id}/receipt")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<byte[]> receipt(Authentication authentication, @PathVariable Long id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("receipt-" + id + ".pdf").build().toString())
                .body(paymentService.receipt(authentication.getName(), id));
    }

}
