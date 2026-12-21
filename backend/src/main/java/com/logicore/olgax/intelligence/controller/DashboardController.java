package com.logicore.olgax.intelligence.controller;

import com.logicore.olgax.intelligence.dto.CashFlowForecastResponse;
import com.logicore.olgax.intelligence.dto.DashboardSummaryResponse;
import com.logicore.olgax.intelligence.service.DashboardService;
import com.logicore.olgax.intelligence.service.ForecastingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Provides the dashboard controller controller for the Intelligence module.
 *
 * @author Olgax development team
 */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class DashboardController {

    private final DashboardService dashboardService;
    private final ForecastingService forecastingService;

    public DashboardController(DashboardService dashboardService, ForecastingService forecastingService) {
        this.dashboardService = dashboardService;
        this.forecastingService = forecastingService;
    }

    @GetMapping("/dashboard/summary")
    public DashboardSummaryResponse summary(Authentication authentication) {
        return dashboardService.summary(authentication.getName());
    }

    @GetMapping("/intelligence/forecast")
    public CashFlowForecastResponse forecast(Authentication authentication) {
        return forecastingService.getForecast(authentication.getName());
    }

    @PostMapping("/intelligence/forecast/refresh")
    public CashFlowForecastResponse refreshForecast(Authentication authentication) {
        return forecastingService.refresh(authentication.getName());
    }
}
