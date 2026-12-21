package com.logicore.olgax.auth.controller;

import com.logicore.olgax.auth.dto.AuditSummaryResponse;
import com.logicore.olgax.auth.dto.BranchResponse;
import com.logicore.olgax.auth.dto.OrganizationResponse;
import com.logicore.olgax.auth.dto.OrganizationUpdateRequest;
import com.logicore.olgax.auth.dto.RoleUpdateRequest;
import com.logicore.olgax.auth.dto.UserResponse;
import com.logicore.olgax.auth.service.OrganizationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * HTTP entry point for Organization Controller; exposes protected Module 1 workflows and enforces the authentication or authorization boundary.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@RestController
@RequestMapping("/api/org")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping
    public OrganizationResponse getOrganization(Authentication authentication) {
        return organizationService.getOrganization(authentication.getName());
    }

    @PutMapping
    public OrganizationResponse updateOrganization(
            Authentication authentication,
            @Valid @RequestBody OrganizationUpdateRequest request,
            HttpServletRequest servletRequest) {
        return organizationService.updateOrganization(
                authentication.getName(), request, servletRequest.getRemoteAddr());
    }

    @GetMapping("/users")
    public List<UserResponse> getUsers(Authentication authentication) {
        return organizationService.getUsers(authentication.getName());
    }

    @GetMapping("/branches")
    public List<BranchResponse> getBranches(Authentication authentication) {
        return organizationService.getBranches(authentication.getName());
    }

    @PutMapping("/users/{id}/role")
    public UserResponse updateRole(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody RoleUpdateRequest request,
            HttpServletRequest servletRequest) {
        return organizationService.updateRole(
                authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @GetMapping("/audit-logs")
    public AuditSummaryResponse auditLogs(
            Authentication authentication,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return organizationService.getAuditLogs(
                authentication.getName(), action, from, to, page, size);
    }
}
