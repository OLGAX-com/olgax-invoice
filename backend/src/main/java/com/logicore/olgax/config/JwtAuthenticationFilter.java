package com.logicore.olgax.config;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.service.AuthSessionService;
import com.logicore.olgax.common.security.CurrentUserAccess;
import com.logicore.olgax.common.security.BranchScope;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Spring security configuration component for Jwt Authentication Filter that governs JWT or protected API access.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;
    private final CurrentUserAccess currentUserAccess;
    private final AuthSessionService sessions;

    public JwtAuthenticationFilter(
            JwtService jwtService, CurrentUserAccess currentUserAccess, AuthSessionService sessions) {
        this.jwtService = jwtService;
        this.currentUserAccess = currentUserAccess;
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = authorization.substring(7).trim();
            try {
                String subject = jwtService.extractUsername(token);
                if (subject != null && jwtService.isTokenValid(token, subject)) {
                    Long userId = jwtService.extractUserId(token);
                    Long organizationId = jwtService.extractOrganizationId(token);
                    currentUserAccess.authenticatedUser(userId, organizationId, jwtService.extractRole(token))
                            .filter(user -> sessions.isActive(jwtService.extractSessionId(token), organizationId, userId))
                            .ifPresent(user -> authenticate(user, currentUserAccess.branchScope(
                                    user, organizationId, branchHeader(request))));
                }
            } catch (AccessDeniedException exception) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Branch access is required");
                return;
            } catch (JwtException | IllegalArgumentException exception) {
                LOGGER.debug("Ignoring invalid bearer token: {}", exception.getMessage());
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    private String branchHeader(HttpServletRequest request) {
        if ("GET".equals(request.getMethod()) && request.getServletPath().equals("/api/org/branches")) {
            return null;
        }
        return request.getHeader("X-Branch-Id");
    }

    private void authenticate(User user, BranchScope scope) {
        var authentication = new UsernamePasswordAuthenticationToken(
                "user:" + user.getId(), null, user.getAuthorities());
        authentication.setDetails(scope);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
