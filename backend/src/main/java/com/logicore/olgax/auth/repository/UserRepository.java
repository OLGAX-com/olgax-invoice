package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

/**
 * Spring Data repository for User Repository, providing persistence and lookup operations for Module 1 records.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCaseAndRole(String email, RoleType role);

    List<User> findAllByEmailIgnoreCase(String email);

    default Optional<User> findByEmailIgnoreCase(String emailOrIdentity) {
        if (emailOrIdentity == null) {
            return Optional.empty();
        }
        if (emailOrIdentity.startsWith("user:")) {
            try {
                return findById(Long.parseLong(emailOrIdentity.substring("user:".length())));
            } catch (NumberFormatException exception) {
                return Optional.empty();
            }
        }
        int separator = emailOrIdentity.lastIndexOf(':');
        if (separator > 0) {
            try {
                RoleType role = RoleType.valueOf(emailOrIdentity.substring(separator + 1).toUpperCase());
                return findByEmailIgnoreCaseAndRole(emailOrIdentity.substring(0, separator), role);
            } catch (IllegalArgumentException ignored) {
                // Treat non-role-qualified values as ordinary email addresses.
            }
        }
        return findAllByEmailIgnoreCase(emailOrIdentity).stream()
                .min((left, right) -> Integer.compare(rolePriority(left.getRole()), rolePriority(right.getRole())));
    }

    private static int rolePriority(RoleType role) {
        return switch (role) {
            case ADMIN -> 0;
            case MANAGER -> 1;
            case CLIENT -> 2;
        };
    }

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndRole(String email, RoleType role);

    Optional<User> findByIdAndOrganizationId(Long id, Long organizationId);

    List<User> findAllByOrganizationIdOrderByFullNameAsc(Long organizationId);

    Optional<User> findFirstByOrganizationIdAndRoleInOrderByFullNameAsc(
            Long organizationId, Collection<RoleType> roles);

    long countByOrganizationIdAndFaceEnrolledTrue(Long organizationId);

    long countByOrganizationIdAndRole(Long organizationId, RoleType role);
}
