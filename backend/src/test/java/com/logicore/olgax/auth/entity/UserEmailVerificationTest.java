package com.logicore.olgax.auth.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserEmailVerificationTest {

    @Test
    void requiresAnActiveAndVerifiedEmailToEnableTheAccount() {
        User user = User.create(
                Organization.create("Olgax", "admin@example.test", null, "USD"),
                "Administrator",
                "admin@example.test",
                "encoded-password",
                null,
                RoleType.ADMIN);

        assertFalse(user.isEnabled());

        user.setEmailVerified(true);
        assertTrue(user.isEnabled());

        user.setStatus(User.UserStatus.LOCKED);
        assertFalse(user.isEnabled());
    }
}
