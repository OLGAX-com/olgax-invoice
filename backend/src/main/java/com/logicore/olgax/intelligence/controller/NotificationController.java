package com.logicore.olgax.intelligence.controller;

import com.logicore.olgax.intelligence.dto.NotificationAlertDto;
import com.logicore.olgax.intelligence.dto.NotificationCenterResponse;
import com.logicore.olgax.intelligence.dto.ReminderRuleDto;
import com.logicore.olgax.intelligence.dto.ReminderRuleRequest;
import com.logicore.olgax.intelligence.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Provides the notification controller controller for the Intelligence module.
 *
 * @author Olgax development team
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CLIENT')")
    public NotificationCenterResponse list(Authentication authentication) {
        return notificationService.list(authentication.getName());
    }

    @PutMapping("/{id}/read")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CLIENT')")
    public NotificationAlertDto markRead(Authentication authentication, @PathVariable Long id) {
        return notificationService.markRead(authentication.getName(), id);
    }

    @GetMapping("/reminders/rules")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ReminderRuleDto reminderRules(Authentication authentication) {
        return notificationService.getReminderRule(authentication.getName());
    }

    @PostMapping("/reminders/rules")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ReminderRuleDto updateReminderRules(
            Authentication authentication, @Valid @RequestBody ReminderRuleRequest request) {
        return notificationService.saveReminderRule(authentication.getName(), request);
    }
}
