
package com.olgax.invoice.payment.controller;

import com.olgax.invoice.payment.dto.RefundRequest;
import com.olgax.invoice.payment.dto.RefundResponse;
import com.olgax.invoice.payment.service.RefundService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments/{paymentId}/refunds")
@RequiredArgsConstructor
public class RefundController {

    private final RefundService refundService;

    @PostMapping
    public ResponseEntity<RefundResponse> createRefund(
            @PathVariable Long paymentId,
            @RequestParam Long organizationId,
            @Valid @RequestBody RefundRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(refundService.createRefund(
                        paymentId,
                        organizationId,
                        request));
    }

    @GetMapping
    public ResponseEntity<List<RefundResponse>> getRefunds(
            @PathVariable Long paymentId,
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                refundService.getRefunds(
                        paymentId,
                        organizationId));
    }
}
