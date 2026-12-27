package com.logicore.olgax.payment.controller;

import com.logicore.olgax.payment.dto.PayHereCheckoutResponse;
import com.logicore.olgax.payment.dto.PayHereStatusResponse;
import com.logicore.olgax.payment.service.PayHereService;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payhere")
public class PayHereController {

    private final PayHereService payHereService;

    public PayHereController(PayHereService payHereService) {
        this.payHereService = payHereService;
    }

    @PostMapping("/checkout/{invoiceId}")
    @PreAuthorize("hasRole('CLIENT')")
    public PayHereCheckoutResponse checkout(
            Authentication authentication,
            @PathVariable Long invoiceId) {

        return payHereService.checkout(
                authentication.getName(),
                invoiceId);
    }

    @GetMapping("/status/{orderId}")
    @PreAuthorize("hasRole('CLIENT')")
    public PayHereStatusResponse status(
            Authentication authentication,
            @PathVariable String orderId) {

        return payHereService.status(
                authentication.getName(),
                orderId);
    }

    @PostMapping(
            value = "/notify",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE
    )
    public ResponseEntity<String> notifyPayment(
            @RequestParam("merchant_id") String merchantId,
            @RequestParam("order_id") String orderId,
            @RequestParam("payment_id") String paymentId,
            @RequestParam("payhere_amount") String amount,
            @RequestParam("payhere_currency") String currency,
            @RequestParam("status_code") String statusCode,
            @RequestParam("md5sig") String signature) {

        payHereService.notifyPayment(
                merchantId,
                orderId,
                paymentId,
                amount,
                currency,
                statusCode,
                signature);

        return ResponseEntity.ok("OK");
    }
}