package com.olgax.invoice.payment.controller;

import com.olgax.invoice.payment.dto.PaymentRequest;
import com.olgax.invoice.payment.dto.PaymentResponse;
import com.olgax.invoice.payment.service.PaymentService;
import com.olgax.invoice.payment.service.PaymentReceiptService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    private final PaymentReceiptService paymentReceiptService;

    @PostMapping
    public ResponseEntity<PaymentResponse> recordPayment(
            @Valid @RequestBody PaymentRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(paymentService.recordPayment(request));
    }

    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getAllPayments(
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                paymentService.getAllPayments(organizationId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @PathVariable Long id,
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                paymentService.getPaymentById(
                        id, organizationId));
    }

    @GetMapping("/{id}/receipt")
    public ResponseEntity<byte[]> downloadReceipt(
            @PathVariable Long id,
            @RequestParam Long organizationId) {

        byte[] pdf = paymentReceiptService
                .generateReceipt(id, organizationId);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=receipt-"
                                + id + ".pdf")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentLength(pdf.length)
                .body(pdf);
    }
}