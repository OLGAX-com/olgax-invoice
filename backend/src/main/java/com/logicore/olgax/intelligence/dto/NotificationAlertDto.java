package com.logicore.olgax.intelligence.dto;

import com.logicore.olgax.intelligence.entity.NotificationAlert;

import java.time.LocalDateTime;

public record NotificationAlertDto(
        Long id,
        NotificationAlert.AlertType type,
        String title,
        String message,
        boolean isRead,
        LocalDateTime createdAt) {

    public static NotificationAlertDto from(NotificationAlert alert) {
        return new NotificationAlertDto(
                alert.getId(),
                alert.getType(),
                alert.getTitle(),
                alert.getMessage(),
                alert.isRead(),
                alert.getCreatedAt());
    }
}
