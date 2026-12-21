package com.logicore.olgax.payment.entity;

import com.logicore.olgax.common.security.BranchScope;
import org.hibernate.annotations.Filter;

import com.logicore.olgax.auth.entity.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/**
 * Provides the expense entity for the Payment module.
 *
 * @author Olgax development team
 */
@Entity
@Filter(name = BranchScope.FILTER, condition = BranchScope.CONDITION, deduceAliasInjectionPoints = false)
@Table(name = "expenses")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false, updatable = false)
    private Long branchId;

    public enum ApprovalStatus {
        NOT_REQUIRED,
        PENDING_APPROVAL,
        APPROVED,
        REJECTED
    }

    public enum PaymentStatus {
        PAID,
        UNPAID
    }

    @Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApprovalStatus approvalStatus = ApprovalStatus.NOT_REQUIRED;

    @Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    @Column(length = 200)
    private String vendor;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate expenseDate;

    private LocalDate paidOn;

    @Column(length = 3)
    private String currency;

    @Column(length = 100)
    private String category;

    @Column(length = 1000)
    private String receiptImageUrl;

    @Column(columnDefinition = "TEXT")
    private String ocrRawText;

    @Column(precision = 7, scale = 4)
    private BigDecimal ocrConfidenceScore;

    @Column(nullable = false)
    private boolean requiresManualCheck;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static Expense create(Organization organization) {
        Expense expense = new Expense();
        expense.organization = organization;
        expense.currency = organization.getCurrency();
        return expense;
    }

    @PrePersist
    private void setDefaults() {
        if (branchId == null) {
            branchId = BranchScope.branchForInsert();
        }
        if (expenseDate == null) {
            expenseDate = LocalDate.now();
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (approvalStatus == null) approvalStatus = ApprovalStatus.NOT_REQUIRED;
        if (paymentStatus == null) paymentStatus = paidOn == null ? PaymentStatus.UNPAID : PaymentStatus.PAID;
    }
}
