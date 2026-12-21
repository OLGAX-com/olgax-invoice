package com.logicore.olgax.common.security;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.Branch;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.MembershipRepository;
import com.logicore.olgax.auth.repository.BranchRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.List;

/**
 * Authorization utility for Current User Access that enforces branch and tenant access boundaries in Module 1.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class CurrentUserAccess {
    private final UserRepository users;
    private final MembershipRepository memberships;
    private final BranchRepository branches;

    public CurrentUserAccess(UserRepository users, MembershipRepository memberships, BranchRepository branches) {
        this.users = users;
        this.memberships = memberships;
        this.branches = branches;
    }

    @Transactional(readOnly = true)
    public BranchScope branchScope(User user, Long organizationId, String requestedBranch) {
        if (user.getRole() == RoleType.CLIENT) {
            return new BranchScope(organizationId, 0L, null, null);
        }
        List<Branch> permitted = permittedBranches(user, organizationId);
        Long selected = null;
        if (requestedBranch != null && !requestedBranch.isBlank()) {
            selected = permitted.stream().map(Branch::getId)
                    .filter(id -> id.toString().equals(requestedBranch))
                    .findFirst().orElseThrow(() -> new AccessDeniedException("Branch access is required"));
        }
        Long selectedId = selected;
        Long writeBranch = permitted.stream().filter(Branch::isActive)
                .filter(branch -> selectedId == null || selectedId.equals(branch.getId()))
                .map(Branch::getId).findFirst().orElse(null);
        return new BranchScope(organizationId, user.getRole() == RoleType.ADMIN ? 0L : user.getId(),
                selectedId, writeBranch);
    }

    public List<Branch> permittedBranches(User user, Long organizationId) {
        return switch (user.getRole()) {
            case ADMIN -> branches.findAllByOrganizationIdOrderByDefaultBranchDescIdAsc(organizationId);
            case MANAGER -> branches.findAssignedBranches(organizationId, user.getId());
            case CLIENT -> List.of();
        };
    }

    @Transactional(readOnly = true)
    public Optional<User> authenticatedUser(Long userId, Long organizationId, String tokenRole) {
        if (userId == null || organizationId == null || tokenRole == null) {
            return Optional.empty();
        }
        return users.findByIdAndOrganizationId(userId, organizationId)
                .filter(User::isEnabled)
                .filter(user -> Objects.equals(user.getRole().name(), tokenRole))
                .filter(user -> memberships.existsByOrganizationIdAndUserIdAndActiveTrue(organizationId, userId));
    }

    @Transactional(readOnly = true)
    public User requireOrganizationStaff(String identity) {
        return users.findByEmailIgnoreCase(identity)
                .filter(User::isEnabled)
                .filter(user -> user.getRole() == RoleType.ADMIN || user.getRole() == RoleType.MANAGER)
                .orElseThrow(() -> new AccessDeniedException("Organization staff access is required"));
    }
}
