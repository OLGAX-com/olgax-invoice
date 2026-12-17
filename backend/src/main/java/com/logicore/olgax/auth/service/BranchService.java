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

import java.util.List;
import java.util.Set;

@Service
public class BranchService {
    private final BranchRepository branches;
    private final UserRepository users;
    private final CurrentUserAccess access;
    private final JdbcTemplate jdbc;

    public BranchService(BranchRepository branches, UserRepository users, CurrentUserAccess access, JdbcTemplate jdbc) {
        this.branches = branches;
        this.users = users;
        this.access = access;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<Branch> list(String identity) {
        var actor = access.requireOrganizationStaff(identity);
        return access.permittedBranches(actor, actor.getOrganization().getId());
    }

    @Transactional
    public Branch create(String name) {
        return branches.save(Branch.create(organizationId(), name.strip()));
    }

    @Transactional
    public void close(Long id) {
        long organizationId = organizationId();
        var branch = branches.findById(id).filter(entry -> entry.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Branch", "id", id));
        if (branch.isDefaultBranch()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The default branch must stay active");
        }
        branch.close();
    }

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
