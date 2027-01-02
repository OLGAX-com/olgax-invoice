package com.logicore.olgax.billing.entity;

import com.logicore.olgax.common.security.BranchScope;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

import com.logicore.olgax.auth.entity.Organization;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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
import jakarta.persistence.OneToOne;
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

@Entity
@Filter(name = BranchScope.FILTER, condition = BranchScope.CONDITION, deduceAliasInjectionPoints = false)
@FilterDef(name = BranchScope.FILTER, autoEnabled = true, parameters = {
        @ParamDef(name = "scopeOrganization", type = Long.class, resolver = BranchScope.OrganizationParameter.class),
        @ParamDef(name = "scopeBranch", type = Long.class, resolver = BranchScope.BranchParameter.class),
        @ParamDef(name = "scopeStaffUser", type = Long.class, resolver = BranchScope.StaffParameter.class)
})
@Table(name = "invoices")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
/** Represents a Invoice billing record. */
public class Invoice {

/** Represents a InvoiceStatus billing record. */
    public enum InvoiceStatus {
        DRAFT,
        SENT,
        PARTIALLY_PAID,
        PAID,
        OVERDUE,
        CANCELLED
    }

/** Represents a PaymentProgress billing record. */
    public enum PaymentProgress {
        UNPAID,
        PARTIALLY_PAID,
        PAID
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false, updatable = false)
    private Long branchId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentProgress paymentProgress = PaymentProgress.UNPAID;

    @Column(nullable = false)
    private boolean overdue;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quotation_id", unique = true)
    private Quotation quotation;

    @Column(nullable = false, unique = true, length = 100)
    private String invoiceNumber;

    @Column(nullable = false)
    private LocalDate issueDate;

    @Column(nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvoiceStatus status = InvoiceStatus.DRAFT;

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

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(length = 128)
    private String hashSignature;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @ToString.Exclude
    private List<InvoiceItem> items = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime issuedAt;

    private LocalDateTime publishedAt;

    private Long selectedDiscountId;
    private Long selectedTaxId;

    @Column(length = 3)
    private String draftCurrency;

    private LocalDateTime voidedAt;

    @Column(length = 500)
    private String voidReason;

    @Embedded
    private InvoiceIssueSnapshot issueSnapshot;

    public InvoiceIssueSnapshot documentDetails() {
        return issueSnapshot == null ? InvoiceIssueSnapshot.capture(this) : issueSnapshot;
    }

    public BigDecimal outstanding() {
        return grandTotal.subtract(amountPaid).max(BigDecimal.ZERO);
    }

    public boolean isVisibleInPortal() {
        return issuedAt != null && status != InvoiceStatus.DRAFT
                && status != InvoiceStatus.CANCELLED;
    }

    public static Invoice create(
            Organization organization,
            Client client,
            String invoiceNumber,
            LocalDate issueDate,
            LocalDate dueDate) {
        Invoice invoice = new Invoice();
        invoice.organization = organization;
        invoice.draftCurrency = organization.getCurrency();
        invoice.client = client;
        invoice.invoiceNumber = invoiceNumber;
        invoice.issueDate = issueDate;
        invoice.dueDate = dueDate;
        invoice.status = InvoiceStatus.DRAFT;
        return invoice;
    }

    @PrePersist
    private void setDefaults() {
        if (branchId == null) {
            branchId = quotation == null ? BranchScope.branchForInsert() : 0L;
        }
        if (issueDate == null) {
            issueDate = LocalDate.now();
        }
        if (status == null) {
            status = InvoiceStatus.DRAFT;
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
        if (amountPaid == null) {
            amountPaid = BigDecimal.ZERO;
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (paymentProgress == null) {
            paymentProgress = PaymentProgress.UNPAID;
        }
    }
}
