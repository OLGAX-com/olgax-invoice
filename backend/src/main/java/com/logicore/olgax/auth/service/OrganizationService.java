package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.dto.AuditSummaryResponse;
import com.logicore.olgax.auth.dto.BranchResponse;
import com.logicore.olgax.auth.dto.OrganizationResponse;
import com.logicore.olgax.auth.dto.OrganizationUpdateRequest;
import com.logicore.olgax.auth.dto.RoleUpdateRequest;
import com.logicore.olgax.auth.dto.UserResponse;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.common.security.CurrentUserAccess;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * Provides the organization service service for the Auth module.
 *
 * @author Olgax development team
 */
@Service
public class OrganizationService {

    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final CurrentUserAccess currentUserAccess;

/**
 * Executes the organization service operation for this service.
 * @param userRepository input supplied for the operation
 * @param auditLogService input supplied for the operation
 * @param currentUserAccess input supplied for the operation
 */
    public OrganizationService(
            UserRepository userRepository,
            AuditLogService auditLogService,
            CurrentUserAccess currentUserAccess) {
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.currentUserAccess = currentUserAccess;
    }

/**
 * Executes the get organization operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public OrganizationResponse getOrganization(String email) {
        return OrganizationResponse.from(getUser(email).getOrganization());
    }

/**
 * Executes the update organization operation for this service.
 * @param email input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public OrganizationResponse updateOrganization(
            String email, OrganizationUpdateRequest request, String ipAddress) {
        User actor = requireAdmin(email);
        var organization = actor.getOrganization();
        organization.setName(request.name().trim());
        organization.setTaxId(normalize(request.taxId()));
        organization.setCurrency(normalize(request.currency()));
        organization.setBankDetails(normalize(request.bankDetails()));
        if (request.email() != null) {
            organization.setEmail(normalize(request.email()));
        }
        if (request.phone() != null) {
            organization.setPhone(normalize(request.phone()));
        }
        if (request.address() != null) {
            organization.setAddress(normalize(request.address()));
        }
        if (request.timezone() != null) {
            String timezone = normalize(request.timezone());
            try {
                organization.setTimezone(timezone == null ? null : java.time.ZoneId.of(timezone).getId());
            } catch (java.time.DateTimeException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid business timezone");
            }
        }
        auditLogService.record(
                "ORG_UPDATED", actor, "Organization", organization.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return OrganizationResponse.from(organization);
    }

/**
 * Executes the get users operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<UserResponse> getUsers(String email) {
        User actor = requireAdmin(email);
        return userRepository.findAllByOrganizationIdOrderByFullNameAsc(actor.getOrganization().getId())
                .stream().map(UserResponse::from).toList();
    }

/**
 * Executes the get branches operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<BranchResponse> getBranches(String email) {
        User actor = currentUserAccess.requireOrganizationStaff(email);
        return currentUserAccess.permittedBranches(actor, actor.getOrganization().getId())
                .stream()
                .map(BranchResponse::from)
                .toList();
    }

/**
 * Executes the update role operation for this service.
 * @param email input supplied for the operation
 * @param userId input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public UserResponse updateRole(
            String email, Long userId, RoleUpdateRequest request, String ipAddress) {
        User actor = requireAdmin(email);
        if (request.role() != RoleType.MANAGER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A user role can only be MANAGER");
        }
        User target = userRepository.findByIdAndOrganizationId(
                        userId, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        RoleType oldRole = target.getRole();
        if (oldRole != RoleType.MANAGER) {
            throw new AccessDeniedException("Only existing staff accounts can be edited here");
        }
        target.setRole(request.role());
        auditLogService.record(
                "ROLE_CHANGED", actor, "User", target.getId().toString(),
                ipAddress, null, null, oldRole.name() + "->" + request.role().name());
        return UserResponse.from(target);
    }

/**
 * Executes the get audit logs operation for this service.
 * @param email input supplied for the operation
 * @param action input supplied for the operation
 * @param from input supplied for the operation
 * @param to input supplied for the operation
 * @param page input supplied for the operation
 * @param size input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public AuditSummaryResponse getAuditLogs(
            String email, String action, LocalDate from, LocalDate to, int page, int size) {
        User actor = requireAdmin(email);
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
        return currentUserAccess.requireOrganizationStaff(email);
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
