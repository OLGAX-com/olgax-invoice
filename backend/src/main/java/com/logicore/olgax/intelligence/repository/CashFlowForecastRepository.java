package com.logicore.olgax.intelligence.repository;

import com.logicore.olgax.intelligence.entity.CashFlowForecast;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CashFlowForecastRepository extends JpaRepository<CashFlowForecast, Long> {
    List<CashFlowForecast> findAllByOrganizationIdAndForecastRunDateOrderByTargetDateAsc(
            Long organizationId, LocalDateTime forecastRunDate);

    @Query("select max(forecast.forecastRunDate) from CashFlowForecast forecast "
            + "where forecast.organization.id = :organizationId")
    Optional<LocalDateTime> findLatestRunDate(@Param("organizationId") Long organizationId);

    void deleteAllByOrganizationId(Long organizationId);
}
