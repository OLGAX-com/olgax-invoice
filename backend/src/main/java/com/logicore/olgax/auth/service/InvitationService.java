package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.OrganizationRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.common.security.CurrentUserAccess;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Module 1 security and domain service for Invitation Service workflows, including authentication, session, organization, branch, invitation, risk, or audit behavior.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class InvitationService {
    private final SecureRandom random = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final OrganizationRepository organizations;
    private final ClientRepository clients;
    private final UserRepository users;
    private final CurrentUserAccess access;
    private final PasswordEncoder passwords;
    private final EmailOtpService emailOtpService;
    private final String frontendUrl;

/**
 * Executes the invitation service operation for Module 1.
 * @param jdbc the jdbc used to complete this operation
 * @param organizations the organizations used to complete this operation
 * @param clients the clients used to complete this operation
 * @param users the users used to complete this operation
 * @param access the access used to complete this operation
 * @param passwords the passwords used to complete this operation
 */
    public InvitationService(JdbcTemplate jdbc, OrganizationRepository organizations, ClientRepository clients,
                             UserRepository users, CurrentUserAccess access, PasswordEncoder passwords,
                             EmailOtpService emailOtpService,
                             @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.jdbc = jdbc;
        this.organizations = organizations;
        this.clients = clients;
        this.users = users;
        this.access = access;
        this.passwords = passwords;
        this.emailOtpService = emailOtpService;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
    }

/**
 * Executes the issue operation for Module 1.
 * @param identity the identity used to complete this operation
 * @param email the email used to complete this operation
 * @param fullName the full name used to complete this operation
 * @param clientId the client id used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public String issue(String identity, String email, String fullName, Long clientId) {
        return issue(identity, email, fullName, clientId, clientId == null ? RoleType.MANAGER : RoleType.CLIENT, null);
    }

/**
 * Executes the issue operation for Module 1.
 * @param identity the identity used to complete this operation
 * @param email the email used to complete this operation
 * @param fullName the full name used to complete this operation
 * @param clientId the client id used to complete this operation
 * @param requestedRole the requested role used to complete this operation
 * @param branchId the branch id used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public String issue(String identity, String email, String fullName, Long clientId, RoleType requestedRole, Long branchId) {
        User actor = access.requireOrganizationStaff(identity);
        RoleType role = clientId != null ? RoleType.CLIENT : requestedRole == null ? RoleType.MANAGER : requestedRole;
        if (actor.getRole() != RoleType.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Organization administrator access is required");
        }
        Long organizationId = actor.getOrganization().getId();
        if (clientId != null) {
            var client = clients.findByIdAndOrganizationId(clientId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Client", "id", clientId));
            if (client.getPortalUser() != null || !client.isActive()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "An active client without a portal account is required");
            }
        }
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCaseAndRole(normalizedEmail, role)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email and role already exists");
        }
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        jdbc.update("""
                INSERT INTO access_invitations
                    (token_hash, organization_id, client_id, branch_id, email, full_name, role, expires_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP(6) + INTERVAL 48 HOUR)
                """, digest(token), organizationId, clientId, branchId, normalizedEmail, fullName.strip(), role.name());
        emailOtpService.sendInvitationEmail(normalizedEmail, fullName.strip(),
                frontendUrl + "/accept-invite?token=" + token);
        return token;
    }

/**
 * Executes the accept operation for Module 1.
 * @param token the token used to complete this operation
 * @param password the password used to complete this operation
 * @return the result of the completed Module 1 operation
 */
    @Transactional
    public RoleType accept(String token, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must fit within 72 UTF-8 bytes");
        }
        String hash = digest(token);
        var invitation = jdbc.query("""
                SELECT organization_id, client_id, branch_id, email, full_name, role FROM access_invitations
                WHERE token_hash = ? AND accepted_at IS NULL AND expires_at > CURRENT_TIMESTAMP(6)
                FOR UPDATE
                """, (row, index) -> new PendingInvitation(row.getLong("organization_id"),
                row.getObject("client_id", Long.class), row.getObject("branch_id", Long.class),
                row.getString("email"), row.getString("full_name"),
                RoleType.valueOf(row.getString("role"))), hash).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invitation is invalid or expired"));
        var organization = organizations.findById(invitation.organizationId()).orElseThrow();
        var client = invitation.clientId() == null ? null
                : clients.lockByIdAndOrganizationId(invitation.clientId(), invitation.organizationId())
                        .orElseThrow(() -> new ResourceNotFoundException("Client", "id", invitation.clientId()));
        if (client != null && (!client.isActive() || client.getPortalUser() != null)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This client cannot accept a portal invitation");
        }
        if (users.existsByEmailIgnoreCaseAndRole(invitation.email(), invitation.role())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account already exists for this invitation");
        }
        var user = User.create(organization, invitation.fullName(), invitation.email(),
                passwords.encode(password), null, invitation.role());
        user.setEmailVerified(true);
        user = users.saveAndFlush(user);
        if (client != null) {
            client.setPortalUser(user);
        }
        jdbc.update("INSERT INTO memberships (organization_id, user_id, active) VALUES (?, ?, TRUE)",
                invitation.organizationId(), user.getId());
        Long membershipId = jdbc.queryForObject(
                "SELECT id FROM memberships WHERE organization_id = ? AND user_id = ?",
                Long.class, invitation.organizationId(), user.getId());
        if (invitation.role() != RoleType.CLIENT) {
            if (invitation.branchId() != null) {
                jdbc.update("INSERT INTO membership_branches (organization_id, membership_id, branch_id) VALUES (?, ?, ?)",
                        invitation.organizationId(), membershipId, invitation.branchId());
            } else {
                jdbc.update("""
                        INSERT INTO membership_branches (organization_id, membership_id, branch_id)
                        SELECT ?, ?, id FROM branches
                        WHERE organization_id = ? AND default_branch = TRUE
                        """, invitation.organizationId(), membershipId, invitation.organizationId());
            }
        }
        jdbc.update("UPDATE access_invitations SET accepted_at = CURRENT_TIMESTAMP(6) WHERE token_hash = ?", hash);
        return invitation.role();
    }

    private String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record PendingInvitation(Long organizationId, Long clientId, Long branchId, String email, String fullName, RoleType role) {}
}
