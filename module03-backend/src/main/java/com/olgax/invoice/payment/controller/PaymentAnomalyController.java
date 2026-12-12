
package com.olgax.invoice.payment.controller;

import com.olgax.invoice.payment.dto.PaymentAnomalyResponse;
import com.olgax.invoice.payment.service.PaymentAnomalyService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments/anomalies")
@RequiredArgsConstructor
public class PaymentAnomalyController {

    private final PaymentAnomalyService anomalyService;

    @GetMapping
    public ResponseEntity<List<PaymentAnomalyResponse>>
    getAnomalies(@RequestParam Long organizationId) {

        return ResponseEntity.ok(
                anomalyService.detectAnomalies(
                        organizationId));
    }
}
