package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByIdAndOrganizationId(Long id, Long organizationId);

    List<User> findAllByOrganizationIdOrderByFullNameAsc(Long organizationId);

    Optional<User> findFirstByOrganizationIdAndRoleInOrderByFullNameAsc(
            Long organizationId, Collection<RoleType> roles);

    long countByOrganizationIdAndFaceEnrolledTrue(Long organizationId);

    long countByOrganizationIdAndRole(Long organizationId, RoleType role);
}
