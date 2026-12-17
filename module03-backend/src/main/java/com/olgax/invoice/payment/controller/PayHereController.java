package com.olgax.invoice.payment.controller;

import com.olgax.invoice.payment.dto.GatewayCheckoutRequest;
import com.olgax.invoice.payment.dto.GatewayCheckoutResponse;
import com.olgax.invoice.payment.service.PayHereService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/gateway/payhere")
@RequiredArgsConstructor
public class PayHereController {

    private final PayHereService payHereService;

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public GatewayCheckoutResponse checkout(
            @Valid @RequestBody GatewayCheckoutRequest request) {

        return payHereService.createCheckout(request);
    }

    @PostMapping(
            value = "/notify",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public void notifyPayment(
            @RequestParam Map<String, String> params) {

        payHereService.handleNotification(params);
    }

    @GetMapping("/status/{orderId}")
    public Map<String, Object> getStatus(
            @PathVariable String orderId,
            @RequestParam Long organizationId) {

        return payHereService.getStatus(
                orderId, organizationId);
    }
}