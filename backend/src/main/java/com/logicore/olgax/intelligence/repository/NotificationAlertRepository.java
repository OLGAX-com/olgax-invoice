package com.logicore.olgax.intelligence.repository;

import com.logicore.olgax.intelligence.entity.NotificationAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationAlertRepository extends JpaRepository<NotificationAlert, Long> {
    List<NotificationAlert> findAllByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
