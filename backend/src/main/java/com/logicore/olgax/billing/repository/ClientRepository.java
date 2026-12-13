package com.logicore.olgax.billing.repository;

import com.logicore.olgax.billing.entity.Client;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long> {
    Optional<Client> findByPortalUserId(Long portalUserId);

    Optional<Client> findByPortalUserIdAndOrganizationId(Long portalUserId, Long organizationId);

    Optional<Client> findByIdAndOrganizationId(Long id, Long organizationId);

    List<Client> findAllByOrganizationIdOrderByNameAsc(Long organizationId);

    boolean existsByEmailIgnoreCaseAndOrganizationId(String email, Long organizationId);

    Optional<Client> findFirstByEmailIgnoreCaseAndOrganizationId(String email, Long organizationId);

    boolean existsByOrganizationIdAndId(Long organizationId, Long id);
}
