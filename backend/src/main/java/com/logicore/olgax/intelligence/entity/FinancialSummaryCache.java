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

/**
 * Provides the financial summary cache entity for the Intelligence module.
 *
 * @author Olgax development team
 */
@Entity
@Table(name = "financial_summary_cache")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FinancialSummaryCache {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false)
    private LocalDate calculatedDate;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal dailyRevenue = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal dailyExpense = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String aiInsightSummary;

    public static FinancialSummaryCache create(
            Organization organization,
            LocalDate calculatedDate,
            BigDecimal dailyRevenue,
            BigDecimal dailyExpense,
            String aiInsightSummary) {
        FinancialSummaryCache cache = new FinancialSummaryCache();
        cache.organization = organization;
        cache.calculatedDate = calculatedDate;
        cache.dailyRevenue = dailyRevenue;
        cache.dailyExpense = dailyExpense;
        cache.aiInsightSummary = aiInsightSummary;
        return cache;
    }

    @PrePersist
    private void setDefaults() {
        if (calculatedDate == null) {
            calculatedDate = LocalDate.now();
        }
        if (dailyRevenue == null) {
            dailyRevenue = BigDecimal.ZERO;
        }
        if (dailyExpense == null) {
            dailyExpense = BigDecimal.ZERO;
        }
    }
}
