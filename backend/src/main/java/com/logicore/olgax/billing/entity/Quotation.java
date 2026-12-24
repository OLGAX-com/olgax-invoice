package com.logicore.olgax.billing.entity;

import com.logicore.olgax.common.security.BranchScope;
import org.hibernate.annotations.Filter;

import com.logicore.olgax.auth.entity.Organization;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Provides the quotation entity for the Billing module.
 *
 * @author Olgax development team
 */
@Entity
@Filter(name = BranchScope.FILTER, condition = BranchScope.CONDITION, deduceAliasInjectionPoints = false)
@Table(name = "quotations")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Quotation {

    public enum QuotationStatus {
        DRAFT,
        SENT,
        ACCEPTED,
        REJECTED,
        CONVERTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    private LocalDateTime acceptedAt;
    private Long acceptedByUserId;

    @Column(length = 500)
    private String acceptanceEvidence;

    private Long selectedTaxId;
    private Long selectedDiscountId;

    @Column(length = 3)
    private String currency;

    @Column(nullable = false, updatable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @Column(nullable = false, unique = true, length = 100)
    private String quotationNumber;

    @Column(nullable = false)
    private LocalDate issueDate;

    private LocalDate validUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuotationStatus status = QuotationStatus.DRAFT;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal discountTotal = BigDecimal.ZERO;

    @Column(length = 150)
    private String discountLabel;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal taxTotal = BigDecimal.ZERO;

    @Column(length = 150)
    private String taxLabel;

    @Column(precision = 9, scale = 4)
    private BigDecimal taxRate;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @OneToMany(mappedBy = "quotation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @ToString.Exclude
    private List<QuotationItem> items = new ArrayList<>();

    public static Quotation create(
            Organization organization,
            Client client,
            String quotationNumber,
            LocalDate issueDate,
            LocalDate validUntil) {
        Quotation quotation = new Quotation();
        quotation.organization = organization;
        quotation.currency = organization.getCurrency();
        quotation.client = client;
        quotation.quotationNumber = quotationNumber;
        quotation.issueDate = issueDate;
        quotation.validUntil = validUntil;
        quotation.status = QuotationStatus.DRAFT;
        return quotation;
    }

    @PrePersist
    private void setDefaults() {
        if (branchId == null) {
            branchId = BranchScope.branchForInsert();
        }
        if (issueDate == null) {
            issueDate = LocalDate.now();
        }
        if (status == null) {
            status = QuotationStatus.DRAFT;
        }
        if (subtotal == null) {
            subtotal = BigDecimal.ZERO;
        }
        if (discountTotal == null) {
            discountTotal = BigDecimal.ZERO;
        }
        if (taxTotal == null) {
            taxTotal = BigDecimal.ZERO;
        }
        if (grandTotal == null) {
            grandTotal = BigDecimal.ZERO;
        }
    }
}
