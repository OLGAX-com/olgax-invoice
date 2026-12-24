package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.config.JwtService;
import io.jsonwebtoken.Claims;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Module 1 security and domain service for Auth Session Service workflows, including authentication, session, organization, branch, invitation, risk, or audit behavior.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class AuthSessionService {
    private final JdbcTemplate jdbc;
    private final JwtService jwt;

    public AuthSessionService(JdbcTemplate jdbc, JwtService jwt) {
        this.jdbc = jdbc;
        this.jwt = jwt;
    }

    @Transactional
    public Tokens open(User user, Long clientId) {
        String id = UUID.randomUUID().toString();
        Tokens tokens = issue(user, clientId, id);
        jdbc.update("""
                INSERT INTO auth_sessions (id, organization_id, user_id, refresh_hash, expires_at)
                VALUES (?, ?, ?, ?, ?)
                """, id, user.getOrganization().getId(), user.getId(),
                digest(tokens.refresh()), expiry(tokens.refresh()));
        return tokens;
    }

    @Transactional
    public Tokens rotate(User user, Long clientId, String previousRefresh, String id) {
        Tokens next = issue(user, clientId, id);
        int updated = jdbc.update("""
                UPDATE auth_sessions SET refresh_hash = ?, expires_at = ?
                WHERE id = ? AND organization_id = ? AND user_id = ?
                    AND expires_at > CURRENT_TIMESTAMP(6) AND refresh_hash = ?
                """, digest(next.refresh()), expiry(next.refresh()), id,
                user.getOrganization().getId(), user.getId(), digest(previousRefresh));
        return updated == 1 ? next : null;
    }

    public boolean isActive(String id, Long organizationId, Long userId) {
        return id != null && Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM auth_sessions
                    WHERE id = ? AND organization_id = ? AND user_id = ?
                        AND expires_at > CURRENT_TIMESTAMP(6))
                """, Boolean.class, id, organizationId, userId));
    }

    public void revoke(String id, Long organizationId, Long userId) {
        jdbc.update("DELETE FROM auth_sessions WHERE id = ? AND organization_id = ? AND user_id = ?",
                id, organizationId, userId);
    }

    public void revokeAll(User user) {
        jdbc.update("DELETE FROM auth_sessions WHERE organization_id = ? AND user_id = ?",
                user.getOrganization().getId(), user.getId());
    }

    private Tokens issue(User user, Long clientId, String id) {
        return new Tokens(jwt.generateSessionToken(user, clientId, id, false),
                jwt.generateSessionToken(user, clientId, id, true));
    }

    private Timestamp expiry(String token) {
        return new Timestamp(jwt.extractClaim(token, Claims::getExpiration).getTime());
    }

    private String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record Tokens(String access, String refresh) {}
}
