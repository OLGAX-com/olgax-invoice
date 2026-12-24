package com.logicore.olgax.payment.controller;

import com.logicore.olgax.payment.dto.ExpenseRequest;
import com.logicore.olgax.payment.dto.ExpenseResponse;
import com.logicore.olgax.payment.dto.OcrExtractionResponse;
import com.logicore.olgax.payment.service.ExpenseService;
import com.logicore.olgax.payment.service.OcrReceiptService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

/**
 * Provides the expense controller controller for the Payment module.
 *
 * @author Olgax development team
 */
@RestController
@RequestMapping("/api/expenses")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class ExpenseController {

    private final ExpenseService expenseService;
    private final OcrReceiptService ocrReceiptService;

    public ExpenseController(ExpenseService expenseService, OcrReceiptService ocrReceiptService) {
        this.expenseService = expenseService;
        this.ocrReceiptService = ocrReceiptService;
    }

    @GetMapping
    public List<ExpenseResponse> list(
            Authentication authentication,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean needsReview,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        return expenseService.list(authentication.getName(), category, needsReview, from, to);
    }

    @PostMapping
    public ExpenseResponse create(
            Authentication authentication,
            @Valid @RequestBody ExpenseRequest request,
            HttpServletRequest servletRequest) {
        return expenseService.create(
                authentication.getName(), request, servletRequest.getRemoteAddr());
    }

    @PostMapping(value = "/upload-ocr", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public OcrExtractionResponse uploadOcr(
            Authentication authentication,
            @RequestParam("file") MultipartFile file) {
        return ocrReceiptService.extract(authentication.getName(), file);
    }

    @GetMapping("/receipts/{organizationId}/{filename:.+}")
    public ResponseEntity<ByteArrayResource> receipt(
            Authentication authentication,
            @PathVariable Long organizationId,
            @PathVariable String filename) {
        OcrReceiptService.ReceiptFile receipt = ocrReceiptService.readReceipt(
                authentication.getName(), organizationId, filename);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(receipt.contentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(receipt.content()));
    }

    @PutMapping("/{id}")
    public ExpenseResponse update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody ExpenseRequest request,
            HttpServletRequest servletRequest) {
        return expenseService.update(
                authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            Authentication authentication,
            @PathVariable Long id,
            HttpServletRequest servletRequest) {
        expenseService.delete(authentication.getName(), id, servletRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }
}
