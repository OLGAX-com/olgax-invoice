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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Provides the reminder rule entity for the Intelligence module.
 *
 * @author Olgax development team
 */
@Entity
@Table(name = "reminder_rules", uniqueConstraints = {
        @UniqueConstraint(name = "uk_reminder_rule_organization", columnNames = "organization_id")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReminderRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false)
    private int daysBeforeDue;

    @Column(nullable = false)
    private int firstOverdueAfterDays;

    @Column(nullable = false)
    private int repeatEveryDays;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal minimumBalance;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public static ReminderRule create(
            Organization organization,
            int daysBeforeDue,
            int firstOverdueAfterDays,
            int repeatEveryDays,
            BigDecimal minimumBalance,
            boolean enabled) {
        ReminderRule rule = new ReminderRule();
        rule.organization = organization;
        rule.daysBeforeDue = daysBeforeDue;
        rule.firstOverdueAfterDays = firstOverdueAfterDays;
        rule.repeatEveryDays = repeatEveryDays;
        rule.minimumBalance = minimumBalance;
        rule.enabled = enabled;
        return rule;
    }

    @PrePersist
    @PreUpdate
    private void updateTimestamp() {
        updatedAt = LocalDateTime.now();
    }
}
