package com.logicore.olgax.auth.controller;

import com.logicore.olgax.auth.entity.Branch;
import com.logicore.olgax.auth.service.BranchService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/**
 * HTTP entry point for Branch Controller; exposes protected Module 1 workflows and enforces the authentication or authorization boundary.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@RestController
@RequestMapping("/api/org")
public class BranchController {
    private final BranchService branches;

    public BranchController(BranchService branches) {
        this.branches = branches;
    }

    @PostMapping("/branches")
    @PreAuthorize("hasRole('ADMIN')")
    public Branch create(@Valid @RequestBody BranchRequest request) {
        return branches.create(request.name(), request.code());
    }

    @PatchMapping("/branches/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public void updateStatus(@PathVariable Long id, @Valid @RequestBody BranchStatusRequest request) {
        branches.updateStatus(id, request.active());
    }

    @DeleteMapping("/branches/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) {
        branches.delete(id);
    }

    @PutMapping("/users/{id}/branches")
    @PreAuthorize("hasRole('ADMIN')")
    public void assign(@PathVariable Long id, @Valid @RequestBody AssignmentRequest request) {
        branches.assign(id, request.branchIds());
    }

    @GetMapping("/users/{id}/branches")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Long> assignments(@PathVariable Long id) {
        return branches.assignments(id);
    }

    public record BranchRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 50) String code) {}
    public record BranchStatusRequest(@NotNull Boolean active) {}
    public record AssignmentRequest(@NotNull Set<@NotNull @Positive Long> branchIds) {}
}
