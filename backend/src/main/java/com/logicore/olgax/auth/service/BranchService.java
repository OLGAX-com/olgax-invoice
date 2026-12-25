package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.Branch;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.repository.BranchRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.common.security.BranchScope;
import com.logicore.olgax.common.security.CurrentUserAccess;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Set;

/**
 * Module 1 security and domain service for Branch Service workflows, including authentication, session, organization, branch, invitation, risk, or audit behavior.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class BranchService {
    private final BranchRepository branches;
    private final UserRepository users;
    private final CurrentUserAccess access;
    private final JdbcTemplate jdbc;

/**
 * Executes the branch service operation for Module 1.
 * @param branches the branches used to complete this operation
 * @param users the users used to complete this operation
 * @param access the access used to complete this operation
 * @param jdbc the jdbc used to complete this operation
 */
    public BranchService(BranchRepository branches, UserRepository users, CurrentUserAccess access, JdbcTemplate jdbc) {
        this.branches = branches;
        this.users = users;
        this.access = access;
        this.jdbc = jdbc;
    }

/**
 * Executes the list operation for Module 1.
 * @param identity the identity used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional(readOnly = true)
    public List<Branch> list(String identity) {
        var actor = access.requireOrganizationStaff(identity);
        return access.permittedBranches(actor, actor.getOrganization().getId());
    }

/**
 * Executes the create operation for Module 1.
 * @param name the name used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public Branch create(String name, String code) {
        Branch branch = Branch.create(organizationId(), name.strip());
        branch.setCode(code == null || code.isBlank() ? null : code.strip());
        return branches.save(branch);
    }

/**
 * Updates a branch open/closed status.
 * @param id the id used to complete this operation
 * @param active whether the branch should be open
 */
    @Transactional
    public void updateStatus(Long id, boolean active) {
        long organizationId = organizationId();
        var branch = branches.findById(id).filter(entry -> entry.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Branch", "id", id));
        if (!active && branch.isActive() && branch.isDefaultBranch()
                && branches.countByOrganizationIdAndIsActiveTrue(organizationId) == 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The last active default branch cannot be closed");
        }
        branch.setActive(active);
        branches.save(branch);
    }

    @Transactional
    public void delete(Long id) {
        long organizationId = organizationId();
        var branch = branches.findById(id).filter(entry -> entry.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Branch", "id", id));
        if (branch.isDefaultBranch()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The default branch cannot be deleted");
        }
        Integer assignmentCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM membership_branches WHERE organization_id = ? AND branch_id = ?",
                Integer.class, organizationId, id);
        if (assignmentCount != null && assignmentCount > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assigned branches cannot be deleted");
        }
        try {
            branches.delete(branch);
            branches.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Branch cannot be deleted because it is in use");
        }
    }

/**
 * Executes the assign operation for Module 1.
 * @param userId the user id used to complete this operation
 * @param branchIds the branch ids used to complete this operation
 */
    @Transactional
    public void assign(Long userId, Set<Long> branchIds) {
        long organizationId = organizationId();
        users.findByIdAndOrganizationId(userId, organizationId)
                .filter(user -> user.getRole() == RoleType.MANAGER)
                .orElseThrow(() -> new ResourceNotFoundException("Staff member", "id", userId));
        var permittedIds = branches.findAllByOrganizationIdOrderByDefaultBranchDescIdAsc(organizationId)
                .stream().map(Branch::getId).toList();
        if (!permittedIds.containsAll(branchIds)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select branches in the current organization");
        }
        Long membershipId = jdbc.queryForObject("""
                SELECT id FROM memberships WHERE organization_id = ? AND user_id = ? FOR UPDATE
                """, Long.class, organizationId, userId);
        jdbc.update("DELETE FROM membership_branches WHERE organization_id = ? AND membership_id = ?",
                organizationId, membershipId);
        for (Long branchId : branchIds) {
            jdbc.update("INSERT INTO membership_branches (organization_id, membership_id, branch_id) VALUES (?, ?, ?)",
                    organizationId, membershipId, branchId);
        }
    }

/**
 * Executes the assignments operation for Module 1.
 * @param userId the user id used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional(readOnly = true)
    public List<Long> assignments(Long userId) {
        long organizationId = organizationId();
        users.findByIdAndOrganizationId(userId, organizationId)
                .filter(user -> user.getRole() == RoleType.MANAGER)
                .orElseThrow(() -> new ResourceNotFoundException("Staff member", "id", userId));
        return branches.findAssignedBranches(organizationId, userId).stream().map(Branch::getId).toList();
    }

    private long organizationId() {
        return BranchScope.current().organizationId();
    }
}
