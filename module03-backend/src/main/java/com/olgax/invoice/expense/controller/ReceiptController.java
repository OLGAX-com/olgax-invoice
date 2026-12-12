package com.olgax.invoice.expense.controller;

import com.olgax.invoice.expense.dto.*;
import com.olgax.invoice.expense.service.ReceiptService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;

import java.util.List;

@RestController
@RequestMapping("/api/receipts")
@RequiredArgsConstructor
public class ReceiptController {

    private final ReceiptService receiptService;

    @PostMapping(
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReceiptUploadResponse> upload(
            @RequestParam Long organizationId,
            @RequestParam("file") MultipartFile file) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(receiptService.upload(
                        organizationId, file));
    }

    @GetMapping
    public ResponseEntity<List<ReceiptResponse>> getReceipts(
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                receiptService.getReceipts(organizationId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReceiptResponse> getReceipt(
            @PathVariable Long id,
            @RequestParam Long organizationId) {

        return ResponseEntity.ok(
                receiptService.getReceipt(
                        id, organizationId));
    }
    @PostMapping("/{id}/review")
    public ResponseEntity<ReceiptResponse> reviewReceipt(
            @PathVariable Long id,
            @RequestParam Long organizationId,
            @Valid @RequestBody ReceiptReviewRequest request) {

        return ResponseEntity.ok(
                receiptService.reviewReceipt(
                        id,
                        organizationId,
                        request));
    }
}