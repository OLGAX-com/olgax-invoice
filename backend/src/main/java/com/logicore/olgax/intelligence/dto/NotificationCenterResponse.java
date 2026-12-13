package com.logicore.olgax.intelligence.dto;

import java.util.List;

public record NotificationCenterResponse(
        long unreadCount,
        List<NotificationAlertDto> alerts) {
}
