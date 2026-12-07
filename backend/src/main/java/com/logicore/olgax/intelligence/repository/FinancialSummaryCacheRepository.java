package com.logicore.olgax.intelligence.repository;

import com.logicore.olgax.intelligence.entity.FinancialSummaryCache;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface FinancialSummaryCacheRepository extends JpaRepository<FinancialSummaryCache, Long> {
    Optional<FinancialSummaryCache> findFirstByOrganizationIdAndCalculatedDateOrderByIdDesc(
            Long organizationId, LocalDate calculatedDate);
}
