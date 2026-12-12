package com.olgax.invoice.payment.controller;

import com.olgax.invoice.payment.dto.PaymentReminderRequest;
import com.olgax.invoice.payment.entity.PaymentReminder;
import com.olgax.invoice.payment.service.PaymentReminderService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payment-reminders")
@RequiredArgsConstructor
public class PaymentReminderController {

    private final PaymentReminderService service;

    @PostMapping
    public ResponseEntity<PaymentReminder> create(
            @Valid @RequestBody
            PaymentReminderRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(service.createReminder(request));
    }

    @GetMapping
    public ResponseEntity<List<PaymentReminder>> getAll(
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                service.getReminders(organizationId));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<PaymentReminder> cancel(
            @PathVariable Long id,
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                service.cancelReminder(
                        id, organizationId));
    }
}