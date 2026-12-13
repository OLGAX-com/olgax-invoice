package com.logicore.olgax.config;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            "a-secure-test-secret-that-is-at-least-32-bytes",
            3_600_000,
            7_200_000);

    @Test
    void includesRoleAwareIdentityAndAccountClaimsInTheToken() {
        Organization organization = Organization.create("Olgax", "owner@example.test", null, "USD");
        ReflectionTestUtils.setField(organization, "id", 7L);
        User user = User.create(
                organization,
                "Manager Member",
                "shared@example.test",
                "encoded-password",
                null,
                RoleType.MANAGER);
        ReflectionTestUtils.setField(user, "id", 42L);

        String token = jwtService.generateToken(user);

        assertEquals("shared@example.test:MANAGER", jwtService.extractUsername(token));
        assertEquals("shared@example.test", jwtService.extractEmail(token));
        assertEquals("MANAGER", jwtService.extractRole(token));
        assertEquals(42L, jwtService.extractUserId(token));
        assertEquals(7L, jwtService.extractOrganizationId(token));
        assertTrue(jwtService.isTokenValid(token, user.getUsername()));
        assertFalse(jwtService.isTokenValid(token, user.getEmail()));
    }

    @Test
    void includesLinkedClientIdInClientTokens() {
        Organization organization = Organization.create("Olgax", "owner@example.test", null, "USD");
        User user = User.create(
                organization,
                "Client",
                "shared@example.test",
                "encoded-password",
                null,
                RoleType.CLIENT);

        String token = jwtService.generateToken(user, 19L);

        assertEquals("shared@example.test:CLIENT", jwtService.extractUsername(token));
        assertEquals(19L, jwtService.extractClientId(token));
    }
}
