package com.logicore.olgax.intelligence.controller;

import com.logicore.olgax.intelligence.dto.FinancialReportResponse;
import com.logicore.olgax.intelligence.dto.FinancialReportResponse.ReportType;
import com.logicore.olgax.intelligence.service.ReportingService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Provides the report controller controller for the Intelligence module.
 *
 * @author Olgax development team
 */
@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class ReportController {

    private final ReportingService reportingService;

    public ReportController(ReportingService reportingService) {
        this.reportingService = reportingService;
    }

    @GetMapping("/{type}")
    public FinancialReportResponse generate(
            Authentication authentication,
            @PathVariable ReportType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long branchId) {
        return reportingService.generate(authentication.getName(), type, from, to, branchId);
    }

    @GetMapping("/{type}/export-csv")
    public ResponseEntity<byte[]> exportCsv(
            Authentication authentication,
            @PathVariable ReportType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long branchId) {
        FinancialReportResponse report = reportingService.generate(authentication.getName(), type, from, to, branchId);
        byte[] content = reportingService.exportCsv(report);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(type.name().toLowerCase() + ".csv").build().toString())
                .body(content);
    }
}
