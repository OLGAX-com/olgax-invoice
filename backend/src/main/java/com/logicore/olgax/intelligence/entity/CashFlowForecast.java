package com.logicore.olgax.intelligence.entity;

import com.logicore.olgax.auth.entity.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "cash_flow_forecasts")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CashFlowForecast {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false)
    private LocalDateTime forecastRunDate;

    @Column(nullable = false)
    private LocalDate targetDate;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal projectedInflow;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal projectedOutflow;

    @Column(precision = 19, scale = 4)
    private BigDecimal confidenceLower;

    @Column(precision = 19, scale = 4)
    private BigDecimal confidenceUpper;

    @PrePersist
    private void setForecastRunDate() {
        if (forecastRunDate == null) {
            forecastRunDate = LocalDateTime.now();
        }
    }
}
