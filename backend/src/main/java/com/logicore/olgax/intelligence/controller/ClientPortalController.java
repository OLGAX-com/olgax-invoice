package com.logicore.olgax.intelligence.controller;

import com.logicore.olgax.intelligence.dto.AssistantQueryRequest;
import com.logicore.olgax.intelligence.dto.AssistantQueryResponse;
import com.logicore.olgax.intelligence.dto.PortalDashboardResponse;
import com.logicore.olgax.intelligence.dto.PortalQuotationDto;
import com.logicore.olgax.intelligence.dto.NotificationAlertDto;
import com.logicore.olgax.intelligence.service.ClientPortalService;
import com.logicore.olgax.intelligence.service.ScopedQueryAssistantService;
import com.logicore.olgax.payment.dto.GatewayCheckoutRequest;
import com.logicore.olgax.payment.dto.GatewayCheckoutResponse;
import com.logicore.olgax.payment.dto.PaymentResponse;
import com.logicore.olgax.payment.entity.Payment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/portal")
@PreAuthorize("hasRole('CLIENT')")
public class ClientPortalController {

    private final ClientPortalService portalService;
    private final ScopedQueryAssistantService assistantService;

    public ClientPortalController(
            ClientPortalService portalService,
            ScopedQueryAssistantService assistantService) {
        this.portalService = portalService;
        this.assistantService = assistantService;
    }

    @GetMapping("/dashboard")
    public PortalDashboardResponse dashboard(Authentication authentication) {
        return portalService.getPortalDashboard(authentication.getName());
    }

    @PostMapping("/quotations/{id}/accept")
    public PortalQuotationDto acceptQuotation(
            Authentication authentication,
            @PathVariable Long id) {
        return portalService.decideQuotation(authentication.getName(), id, true);
    }

    @PostMapping("/quotations/{id}/reject")
    public PortalQuotationDto rejectQuotation(
            Authentication authentication,
            @PathVariable Long id) {
        return portalService.decideQuotation(authentication.getName(), id, false);
    }

    @PostMapping("/notifications/{id}/read")
    public NotificationAlertDto markNotificationRead(
            Authentication authentication,
            @PathVariable Long id) {
        return portalService.markNotificationRead(authentication.getName(), id);
    }

    @PostMapping("/notifications/read-all")
    public int markAllNotificationsRead(Authentication authentication) {
        return portalService.markAllNotificationsRead(authentication.getName());
    }

    @GetMapping("/invoices/{id}/pdf")
    public ResponseEntity<byte[]> invoicePdf(
            Authentication authentication,
            @PathVariable Long id) {

        ClientPortalService.PortalInvoicePdf pdf =
                portalService.invoicePdfDocument(authentication.getName(), id);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("invoice-" + pdf.invoiceNumber() + ".pdf")
                                .build()
                                .toString())
                .body(pdf.content());
    }

    @GetMapping("/payments/{id}/receipt")
    public ResponseEntity<byte[]> paymentReceipt(
            Authentication authentication,
            @PathVariable Long id) {

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("payment-receipt-" + id + ".pdf")
                                .build()
                                .toString())
                .body(portalService.receipt(authentication.getName(), id));
    }

    @PostMapping("/invoices/{id}/checkout")
    public GatewayCheckoutResponse checkout(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody PortalCheckoutRequest request) {

        return portalService.checkout(
                authentication.getName(),
                id,
                request.provider());
    }

    @PostMapping("/invoices/{id}/pay")
    public PaymentResponse pay(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) PortalPaymentRequest request) {

        return portalService.payInvoice(
                authentication.getName(),
                id,
                request == null ? null : request.amount(),
                request == null || request.paymentMethod() == null
                        ? Payment.PaymentMethod.STRIPE
                        : request.paymentMethod());
    }

    @PostMapping("/assistant/query")
    public AssistantQueryResponse query(
            Authentication authentication,
            @Valid @RequestBody AssistantQueryRequest request) {

        return assistantService.answer(
                authentication.getName(),
                request.question());
    }

    public record PortalCheckoutRequest(
            @NotNull GatewayCheckoutRequest.Provider provider) {
    }

    public record PortalPaymentRequest(
            @Positive BigDecimal amount,
            Payment.PaymentMethod paymentMethod) {
    }
}