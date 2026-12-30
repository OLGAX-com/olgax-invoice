package com.logicore.olgax.intelligence.repository;

import com.logicore.olgax.intelligence.entity.NotificationAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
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
            select alert from NotificationAlert alert
            where alert.user.id = :userId
               or alert.client.id in :clientIds
            order by alert.createdAt desc
            """)
    List<NotificationAlert> findClientPortalAlerts(
            @Param("userId") Long userId,
            @Param("clientIds") Collection<Long> clientIds);

    @Query("""
            select alert from NotificationAlert alert
            where alert.id = :alertId
              and (alert.user.id = :userId or alert.client.id in :clientIds)
            """)
    Optional<NotificationAlert> findClientPortalAlert(
            @Param("alertId") Long alertId,
            @Param("userId") Long userId,
            @Param("clientIds") Collection<Long> clientIds);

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

    boolean existsByInvoiceIdAndReminderDateAndType(
            Long invoiceId,
            LocalDate reminderDate,
            NotificationAlert.AlertType type);
}
