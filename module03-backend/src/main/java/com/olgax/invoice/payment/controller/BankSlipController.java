package com.olgax.invoice.payment.controller;

import com.olgax.invoice.payment.dto.BankSlipResponse;
import com.olgax.invoice.payment.dto.BankSlipReviewRequest;
import com.olgax.invoice.payment.service.BankSlipService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/bank-slips")
@RequiredArgsConstructor
public class BankSlipController {

    private final BankSlipService bankSlipService;

    @PostMapping(
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public BankSlipResponse upload(
            @RequestParam Long organizationId,
            @RequestParam Long invoiceId,
            @RequestParam Long clientId,
            @RequestParam("file") MultipartFile file) {

        return bankSlipService.upload(
                organizationId,
                invoiceId,
                clientId,
                file);
    }

    @GetMapping
    public List<BankSlipResponse> list(
            @RequestParam Long organizationId) {

        return bankSlipService.list(organizationId);
    }

    @GetMapping("/{id}")
    public BankSlipResponse getById(
            @PathVariable Long id,
            @RequestParam Long organizationId) {

        return bankSlipService.getById(
                id, organizationId);
    }

    @PostMapping("/{id}/review")
    public BankSlipResponse review(
            @PathVariable Long id,
            @RequestParam Long organizationId,
            @Valid @RequestBody
            BankSlipReviewRequest request) {

        return bankSlipService.review(
                id, organizationId, request);
    }
}