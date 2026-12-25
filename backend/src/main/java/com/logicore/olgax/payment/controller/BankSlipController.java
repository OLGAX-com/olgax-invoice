
package com.logicore.olgax.payment.controller;

import com.logicore.olgax.payment.dto.BankSlipResponse;
import com.logicore.olgax.payment.dto.BankSlipReviewRequest;
import com.logicore.olgax.payment.service.BankSlipService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/bank-slips")
public class BankSlipController {

    private final BankSlipService bankSlipService;

    public BankSlipController(
            BankSlipService bankSlipService) {

        this.bankSlipService = bankSlipService;
    }

    // Client uploads a bank slip.
    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("hasRole('CLIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public BankSlipResponse upload(
            Authentication authentication,
            @RequestParam Long invoiceId,
            @RequestParam("file") MultipartFile file) {

        return bankSlipService.upload(
                authentication.getName(),
                invoiceId,
                file);
    }

    // Client views their own bank slips.
    @GetMapping("/my")
    @PreAuthorize("hasRole('CLIENT')")
    public List<BankSlipResponse> mySlips(
            Authentication authentication) {

        return bankSlipService.clientList(
                authentication.getName());
    }

    // Admin views bank slip submissions.
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<BankSlipResponse> list(
            Authentication authentication) {

        return bankSlipService.adminList(
                authentication.getName());
    }

    // Admin views the original slip image.
    @GetMapping("/{id}/image")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> image(
            Authentication authentication,
            @PathVariable Long id) {

        BankSlipService.SlipImage image =
                bankSlipService.readImage(
                        authentication.getName(),
                        id);

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(
                                image.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "inline")
                .header(
                        "X-Content-Type-Options",
                        "nosniff")
                .body(image.bytes());
    }

    // Admin approves or rejects a bank slip.
    @PostMapping("/{id}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public BankSlipResponse review(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody
            BankSlipReviewRequest request,
            HttpServletRequest servletRequest) {

        return bankSlipService.review(
                authentication.getName(),
                id,
                request,
                servletRequest.getRemoteAddr());
    }
}
