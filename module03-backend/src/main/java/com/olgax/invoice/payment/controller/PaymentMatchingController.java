
package com.olgax.invoice.payment.controller;

import com.olgax.invoice.payment.dto.PaymentMatchingRequest;
import com.olgax.invoice.payment.dto.PaymentMatchingResponse;
import com.olgax.invoice.payment.service.PaymentMatchingService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentMatchingController {

    private final PaymentMatchingService matchingService;

    @PutMapping("/{paymentId}/match")
    public ResponseEntity<PaymentMatchingResponse>
    matchPayment(
            @PathVariable Long paymentId,
            @RequestParam Long organizationId,
            @Valid @RequestBody
            PaymentMatchingRequest request) {

        return ResponseEntity.ok(
                matchingService.matchPayment(
                        paymentId,
                        organizationId,
                        request));
    }
}
