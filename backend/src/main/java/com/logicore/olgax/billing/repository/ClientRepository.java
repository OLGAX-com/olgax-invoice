package com.logicore.olgax.billing.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import com.logicore.olgax.billing.entity.Client;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Provides persistence operations for Client records. */
public interface ClientRepository extends JpaRepository<Client, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select client from Client client where client.id = :id and client.organization.id = :organizationId")
    Optional<Client> lockByIdAndOrganizationId(Long id, Long organizationId);
    Optional<Client> findByPortalUserId(Long portalUserId);

    Optional<Client> findByPortalUserIdAndOrganizationId(Long portalUserId, Long organizationId);

    List<Client> findAllByPortalUserId(Long portalUserId);

    Optional<Client> findByIdAndOrganizationId(Long id, Long organizationId);

    List<Client> findAllByOrganizationIdOrderByNameAsc(Long organizationId);

    boolean existsByEmailIgnoreCaseAndOrganizationId(String email, Long organizationId);

    Optional<Client> findFirstByEmailIgnoreCaseAndOrganizationId(String email, Long organizationId);

    List<Client> findAllByEmailIgnoreCase(String email);

    boolean existsByOrganizationIdAndId(Long organizationId, Long id);
}
