package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

/**
 * Spring Data repository for Audit Log Repository, providing persistence and lookup operations for Module 1 records.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    @Query("""
            select log from AuditLog log
            where log.organization.id = :organizationId
              and (:action is null or log.action = :action)
              and (:startAt is null or log.createdAt >= :startAt)
              and (:endAt is null or log.createdAt < :endAt)
            order by log.createdAt desc
            """)
    Page<AuditLog> findOrganizationLogs(
            @Param("organizationId") Long organizationId,
            @Param("action") String action,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt,
            Pageable pageable);

    long countByOrganizationIdAndActionAndCreatedAtAfter(
            Long organizationId, String action, LocalDateTime createdAfter);

    long countByOrganizationIdAndCreatedAtAfter(Long organizationId, LocalDateTime createdAfter);
}
