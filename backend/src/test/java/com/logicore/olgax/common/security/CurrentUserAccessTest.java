package com.logicore.olgax.common.security;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.MembershipRepository;
import com.logicore.olgax.auth.repository.BranchRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CurrentUserAccessTest {
    private final UserRepository users = mock(UserRepository.class);
    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final CurrentUserAccess access = new CurrentUserAccess(users, memberships, mock(BranchRepository.class));
    private final User user = User.create(null, "Owner", "owner@example.test", "hash", null, RoleType.ADMIN);

    @BeforeEach
    void setUp() {
        user.setEmailVerified(true);
        when(users.findByIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(user));
        when(memberships.existsByOrganizationIdAndUserIdAndActiveTrue(10L, 1L)).thenReturn(true);
    }

    @Test
    void checksLiveOrganizationMembership() {
        assertThat(access.authenticatedUser(1L, 10L, "ADMIN")).contains(user);
        assertThat(access.authenticatedUser(1L, 20L, "ADMIN")).isEmpty();
        when(memberships.existsByOrganizationIdAndUserIdAndActiveTrue(10L, 1L)).thenReturn(false);
        assertThat(access.authenticatedUser(1L, 10L, "ADMIN")).isEmpty();
    }

    @Test
    void deniesStaleRoleAndLockedAccount() {
        user.setRole(RoleType.MANAGER);
        assertThat(access.authenticatedUser(1L, 10L, "ADMIN")).isEmpty();
        user.setStatus(User.UserStatus.LOCKED);
        assertThat(access.authenticatedUser(1L, 10L, "MANAGER")).isEmpty();
    }

    @Test
    void deniesClientOrganizationReads() {
        user.setRole(RoleType.CLIENT);
        when(users.findByEmailIgnoreCase(user.getUsername())).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> access.requireOrganizationStaff(user.getUsername()))
                .isInstanceOf(AccessDeniedException.class);
    }
}
