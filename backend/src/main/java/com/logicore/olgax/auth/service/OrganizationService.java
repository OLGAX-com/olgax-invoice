package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.dto.AuditSummaryResponse;
import com.logicore.olgax.auth.dto.InviteUserRequest;
import com.logicore.olgax.auth.dto.OrganizationResponse;
import com.logicore.olgax.auth.dto.OrganizationUpdateRequest;
import com.logicore.olgax.auth.dto.RoleUpdateRequest;
import com.logicore.olgax.auth.dto.UserResponse;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
public class OrganizationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public OrganizationService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public OrganizationResponse getOrganization(String email) {
        return OrganizationResponse.from(getUser(email).getOrganization());
    }

    @Transactional
    public OrganizationResponse updateOrganization(
            String email, OrganizationUpdateRequest request, String ipAddress) {
        User actor = requireAdmin(email);
        var organization = actor.getOrganization();
        organization.setName(request.name().trim());
        organization.setTaxId(normalize(request.taxId()));
        organization.setCurrency(normalize(request.currency()));
        organization.setBankDetails(normalize(request.bankDetails()));
        auditLogService.record(
                "ORG_UPDATED", actor, "Organization", organization.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return OrganizationResponse.from(organization);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getUsers(String email) {
        User actor = getUser(email);
        return userRepository.findAllByOrganizationIdOrderByFullNameAsc(actor.getOrganization().getId())
                .stream().map(UserResponse::from).toList();
    }

    @Transactional
    public UserResponse inviteUser(String email, InviteUserRequest request, String ipAddress) {
        User actor = requireAdmin(email);
        if (request.role() != RoleType.MANAGER && request.role() != RoleType.STAFF) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invited users must be MANAGER or STAFF");
        }
        String invitedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCaseAndRole(invitedEmail, request.role())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An account with this email and role already exists");
        }
        User invited = userRepository.save(User.create(
                actor.getOrganization(),
                request.fullName().trim(),
                invitedEmail,
                passwordEncoder.encode(request.temporaryPassword()),
                null,
                request.role()));
        invited.setEmailVerified(true);
        auditLogService.record(
                "USER_INVITED", actor, "User", invited.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return UserResponse.from(invited);
    }

    @Transactional
    public UserResponse updateRole(
            String email, Long userId, RoleUpdateRequest request, String ipAddress) {
        User actor = requireAdmin(email);
        if (request.role() != RoleType.MANAGER && request.role() != RoleType.STAFF) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A user role can only be MANAGER or STAFF");
        }
        User target = userRepository.findByIdAndOrganizationId(
                        userId, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        RoleType oldRole = target.getRole();
        if (oldRole != request.role()
                && userRepository.existsByEmailIgnoreCaseAndRole(target.getEmail(), request.role())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An account with this email and role already exists");
        }
        target.setRole(request.role());
        auditLogService.record(
                "ROLE_CHANGED", actor, "User", target.getId().toString(),
                ipAddress, null, null, oldRole.name() + "->" + request.role().name());
        return UserResponse.from(target);
    }

    @Transactional(readOnly = true)
    public AuditSummaryResponse getAuditLogs(
            String email, String action, LocalDate from, LocalDate to, int page, int size) {
        User actor = getUser(email);
        return auditLogService.summary(actor.getOrganization().getId(), action, from, to, page, size);
    }

    private User requireAdmin(String email) {
        User actor = getUser(email);
        if (actor.getRole() != RoleType.ADMIN) {
            throw new AccessDeniedException("Only organization administrators can perform this action");
        }
        return actor;
    }

    private User getUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
