package com.logicore.olgax.config;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Spring security configuration component for Jwt Service that governs JWT or protected API access.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;
    private final long refreshExpirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes long");
        }
        if (expirationMs <= 0) {
            throw new IllegalArgumentException("JWT expiration must be greater than zero");
        }
        if (refreshExpirationMs <= expirationMs) {
            throw new IllegalArgumentException("JWT refresh expiration must exceed access expiration");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    public String generateToken(User user) {
        return generateToken(user, null);
    }

    public String generateToken(User user, Long clientId) {
        return generateToken(user, clientId, "access", expirationMs);
    }

    public String generateRefreshToken(User user) {
        return generateRefreshToken(user, null);
    }

    public String generateRefreshToken(User user, Long clientId) {
        return generateToken(user, clientId, "refresh", refreshExpirationMs);
    }

    private String generateToken(User user, Long clientId, String tokenType, long lifetimeMs) {
        return generateToken(user, clientId, tokenType, lifetimeMs, null);
    }

    public String generateSessionToken(User user, Long clientId, String sessionId, boolean refresh) {
        return generateToken(user, clientId, refresh ? "refresh" : "access",
                refresh ? refreshExpirationMs : expirationMs, sessionId);
    }

    private String generateToken(User user, Long clientId, String tokenType, long lifetimeMs, String sessionId) {
        if (user.getRole() == RoleType.CLIENT && clientId == null) {
            throw new IllegalArgumentException("A client ID is required for CLIENT tokens");
        }

        // Identity, role, tenant, and token-type claims drive authorization after signature
        // validation; a separate subject and identifier keep token identity and replay checks explicit.
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("email", user.getEmail());
        claims.put("role", user.getRole().name());
        claims.put("tokenType", tokenType);
        if (sessionId != null) {
            claims.put("sessionId", sessionId);
        }
        if (user.getOrganization() != null) {
            claims.put("organizationId", user.getOrganization().getId());
        }
        if (user.getRole() == RoleType.CLIENT) {
            claims.put("clientId", clientId);
        }

        Date now = new Date();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(user.getUsername())
                .setId(UUID.randomUUID().toString())
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + lifetimeMs))
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public String extractEmail(String token) {
        return extractClaim(token, claims -> claims.get("email", String.class));
    }

    public Long extractUserId(String token) {
        return extractClaim(token, claims -> {
            Number value = claims.get("userId", Number.class);
            return value == null ? null : value.longValue();
        });
    }

    public Long extractOrganizationId(String token) {
        return extractClaim(token, claims -> {
            Number value = claims.get("organizationId", Number.class);
            return value == null ? null : value.longValue();
        });
    }

    public Long extractClientId(String token) {
        return extractClaim(token, claims -> {
            Number value = claims.get("clientId", Number.class);
            return value == null ? null : value.longValue();
        });
    }

    public String extractRole(String token) {
        return extractClaim(token, claims -> claims.get("role", String.class));
    }

    public String extractSessionId(String token) {
        return extractClaim(token, claims -> claims.get("sessionId", String.class));
    }

    public boolean isRefreshToken(String token) {
        return "refresh".equals(extractClaim(token, claims -> claims.get("tokenType", String.class)));
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        return claimsResolver.apply(parseClaims(token));
    }

    public boolean isTokenValid(String token, String expectedIdentity) {
        try {
            Claims claims = parseClaims(token);
            return expectedIdentity.equals(claims.getSubject())
                    && !"refresh".equals(claims.get("tokenType", String.class))
                    && claims.getExpiration() != null
                    && claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException exception) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
