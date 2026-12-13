package com.logicore.olgax.intelligence.dto;

import com.logicore.olgax.intelligence.entity.ReminderRule;

import java.math.BigDecimal;

public record ReminderRuleDto(
        int daysBeforeDue,
        int firstOverdueAfterDays,
        int repeatEveryDays,
        BigDecimal minimumBalance,
        boolean enabled) {

    public static ReminderRuleDto from(ReminderRule rule) {
        return new ReminderRuleDto(
                rule.getDaysBeforeDue(),
                rule.getFirstOverdueAfterDays(),
                rule.getRepeatEveryDays(),
                rule.getMinimumBalance(),
                rule.isEnabled());
    }
}
