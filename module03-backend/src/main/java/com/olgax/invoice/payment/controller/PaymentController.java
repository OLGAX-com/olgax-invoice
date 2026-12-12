
package com.olgax.invoice.payment.controller;

import com.olgax.invoice.payment.dto.PaymentRequest;
import com.olgax.invoice.payment.dto.PaymentResponse;
import com.olgax.invoice.payment.service.PaymentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    // Record a payment
    @PostMapping
    public ResponseEntity<PaymentResponse> recordPayment(
            @Valid @RequestBody PaymentRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(paymentService.recordPayment(request));
    }

    // Get all payments
    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getAllPayments(
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                paymentService.getAllPayments(organizationId));
    }

    // Get payment details
    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @PathVariable Long id,
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                paymentService.getPaymentById(
                        id, organizationId));
    }
}
