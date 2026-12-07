package com.logicore.olgax.intelligence.repository;

import com.logicore.olgax.intelligence.entity.NotificationAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificationAlertRepository extends JpaRepository<NotificationAlert, Long> {
    List<NotificationAlert> findAllByOrganizationIdOrderByCreatedAtDesc(Long organizationId);

    @Query("""
            select alert from NotificationAlert alert
            where alert.organization.id = :organizationId
              and alert.client is null
              and (alert.user is null or alert.user.id = :userId)
            order by alert.createdAt desc
            """)
    List<NotificationAlert> findUserAlerts(
            @Param("organizationId") Long organizationId,
            @Param("userId") Long userId);

    List<NotificationAlert> findAllByOrganizationIdAndClientIdOrderByCreatedAtDesc(
            Long organizationId, Long clientId);

    @Query("""
            select count(alert) from NotificationAlert alert
            where alert.organization.id = :organizationId
              and alert.client is null
              and alert.isRead = false
              and (alert.user is null or alert.user.id = :userId)
            """)
    long countUnreadUserAlerts(
            @Param("organizationId") Long organizationId,
            @Param("userId") Long userId);

    long countByOrganizationIdAndClientIdAndIsReadFalse(Long organizationId, Long clientId);

    @Query("""
            select alert from NotificationAlert alert
            where alert.id = :alertId
              and alert.organization.id = :organizationId
              and alert.client is null
              and (alert.user is null or alert.user.id = :userId)
            """)
    Optional<NotificationAlert> findUserAlert(
            @Param("alertId") Long alertId,
            @Param("organizationId") Long organizationId,
            @Param("userId") Long userId);

    Optional<NotificationAlert> findByIdAndOrganizationIdAndClientId(
            Long id, Long organizationId, Long clientId);

    boolean existsByOrganizationIdAndClientIdAndTypeAndCreatedAtAfter(
            Long organizationId,
            Long clientId,
            NotificationAlert.AlertType type,
            LocalDateTime createdAt);
}
