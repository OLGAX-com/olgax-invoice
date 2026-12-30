
package com.logicore.olgax.intelligence.controller;

import com.logicore.olgax.intelligence.dto.AssistantQueryRequest;
import com.logicore.olgax.intelligence.dto.AssistantQueryResponse;
import com.logicore.olgax.intelligence.dto.PortalDashboardResponse;
import com.logicore.olgax.intelligence.service.ClientPortalService;
import com.logicore.olgax.intelligence.service.ScopedQueryAssistantService;
import com.logicore.olgax.payment.dto.GatewayCheckoutRequest;
import com.logicore.olgax.payment.dto.GatewayCheckoutResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
        return portalService.dashboard(authentication.getName());
    }

    @GetMapping("/invoices/{id}/pdf")
    public ResponseEntity<byte[]> invoicePdf(
            Authentication authentication,
            @PathVariable Long id) {

        byte[] content = portalService.invoicePdf(
                authentication.getName(), id);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("invoice-" + id + ".pdf")
                                .build().toString())
                .body(content);
    }

    @GetMapping("/payments/{id}/receipt")
    public ResponseEntity<byte[]> paymentReceipt(
            Authentication authentication,
            @PathVariable Long id) {

        byte[] content = portalService.paymentReceipt(
                authentication.getName(), id);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("payment-receipt-" + id + ".pdf")
                                .build().toString())
                .body(content);
    }

    @PostMapping("/invoices/{id}/checkout")
    public GatewayCheckoutResponse checkout(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody PortalCheckoutRequest request) {

        return portalService.checkout(
                authentication.getName(), id, request.provider());
    }

    @PostMapping("/assistant/query")
    public AssistantQueryResponse query(
            Authentication authentication,
            @Valid @RequestBody AssistantQueryRequest request) {

        return assistantService.answer(
                authentication.getName(), request.question());
    }

    public record PortalCheckoutRequest(
            @NotNull GatewayCheckoutRequest.Provider provider) {
    }
}
