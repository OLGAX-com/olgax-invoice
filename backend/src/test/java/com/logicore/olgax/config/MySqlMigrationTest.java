package com.logicore.olgax.config;

import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuthSessionService;
import com.logicore.olgax.auth.service.InvitationService;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.common.security.BranchScope;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "OLGAX_MYSQL_MIGRATION_TEST", matches = "true")
@SpringBootTest(properties = "app.demo-seed.enabled=false")
@Transactional
class MySqlMigrationTest {
    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private UserRepository users;

    @Autowired
    private AuthSessionService sessions;

    @Autowired
    private JwtService jwt;

    @Autowired
    private ExpenseRepository expenses;

    @Autowired
    private InvitationService invitations;

    @Test
    void createsBranchAndMembershipAndScopesNewTransactions() {
        jdbc.update("INSERT INTO organizations (name, created_at) VALUES ('Migration fixture', NOW())");
        Long organizationId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("""
                INSERT INTO users (organization_id, full_name, email, password_hash, role, status,
                    email_verified, face_enrolled, created_at)
                VALUES (?, 'Fixture Owner', 'migration-fixture@example.test', 'fixture', 'ADMIN', 'ACTIVE', 1, 0, NOW())
                """, organizationId);
        Long userId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("""
                INSERT INTO expenses (organization_id, amount, expense_date, requires_manual_check, created_at)
                VALUES (?, 375.25, CURRENT_DATE, 0, NOW())
                """, organizationId);

        Long branchId = jdbc.queryForObject(
                "SELECT id FROM branches WHERE organization_id = ? AND default_branch", Long.class, organizationId);
        assertThat(jdbc.queryForObject("SELECT branch_id FROM expenses WHERE organization_id = ?",
                Long.class, organizationId)).isEqualTo(branchId);
        assertThat(jdbc.queryForObject("""
                SELECT mb.branch_id FROM membership_branches mb
                JOIN memberships m ON m.id = mb.membership_id AND m.organization_id = mb.organization_id
                WHERE m.organization_id = ? AND m.user_id = ? AND m.active
                """, Long.class, organizationId, userId)).isEqualTo(branchId);

        var user = users.findById(userId).orElseThrow();
        var tokens = sessions.open(user, null);
        String sessionId = jwt.extractSessionId(tokens.access());
        assertThat(sessions.isActive(sessionId, organizationId, userId)).isTrue();
        assertThat(sessions.rotate(user, null, tokens.refresh(), sessionId)).isNotNull();
        assertThat(sessions.rotate(user, null, tokens.refresh(), sessionId)).isNull();
        sessions.revokeAll(user);
        assertThat(sessions.isActive(sessionId, organizationId, userId)).isFalse();

        jdbc.update("INSERT INTO branches (organization_id, name) VALUES (?, 'Second branch')", organizationId);
        Long secondBranchId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("""
                INSERT INTO expenses (organization_id, branch_id, amount, expense_date, requires_manual_check, created_at)
                VALUES (?, ?, 800.00, CURRENT_DATE, 0, NOW())
                """, organizationId, secondBranchId);
        Long otherExpenseId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        var authentication = new UsernamePasswordAuthenticationToken("user:" + userId, null, user.getAuthorities());
        authentication.setDetails(new BranchScope(organizationId, userId, null, branchId));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            assertThat(expenses.findAllByOrganizationIdOrderByExpenseDateDesc(organizationId))
                    .extracting(expense -> expense.getBranchId()).containsExactly(branchId);
            assertThat(expenses.findByIdAndOrganizationId(otherExpenseId, organizationId)).isEmpty();
        } finally {
            SecurityContextHolder.clearContext();
        }

        String invitation = invitations.issue("user:" + userId, "staff@example.test", "Test staff", null);
        assertThat(invitations.accept(invitation, "test-password-only-2026")).isEqualTo(RoleType.MANAGER);
        assertThat(users.findByEmailIgnoreCaseAndRole("staff@example.test", RoleType.MANAGER))
                .hasValueSatisfying(staff -> assertThat(staff.isEmailVerified()).isTrue());
        assertThatThrownBy(() -> invitations.accept(invitation, "test-password-only-2026"))
                .hasMessageContaining("Invitation is invalid or expired");
    }
}
