
package com.olgax.invoice.expense.controller;

import com.olgax.invoice.expense.dto.OcrExtractionResponse;
import com.olgax.invoice.expense.service.OcrReceiptService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/expenses/ocr")
@RequiredArgsConstructor
public class OcrReceiptController {

    private final OcrReceiptService ocrReceiptService;

    @PostMapping(
            value = "/extract",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<OcrExtractionResponse> extract(
            @RequestParam("file") MultipartFile file) {

        return ResponseEntity.ok(
                ocrReceiptService.extract(file));
    }
}
