package com.logicore.olgax.intelligence.repository;

import com.logicore.olgax.intelligence.entity.ReminderRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReminderRuleRepository extends JpaRepository<ReminderRule, Long> {
    Optional<ReminderRule> findByOrganizationId(Long organizationId);

    List<ReminderRule> findAllByEnabledTrue();
}
