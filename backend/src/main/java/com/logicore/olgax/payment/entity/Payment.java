package com.logicore.olgax.payment.entity;

import com.logicore.olgax.common.security.BranchScope;
import org.hibernate.annotations.Filter;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.billing.entity.Invoice;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Provides the payment entity for the Payment module.
 *
 * @author Olgax development team
 */
@Entity
@Filter(name = BranchScope.FILTER, condition = BranchScope.CONDITION, deduceAliasInjectionPoints = false)
@Table(name = "payments", indexes = {
        @Index(name = "idx_payment_org_reference", columnList = "organization_id,gateway_reference"),
        @Index(name = "idx_payment_org_anomaly_status", columnList = "organization_id,is_anomaly,status")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

    public enum PaymentMethod {
        CASH,
        BANK_TRANSFER,
        STRIPE,
        PAYPAL,
        PAYHERE
    }

    public enum PaymentStatus {
        COMPLETED,
        PARTIAL,
        PENDING,
        FAILED,
        REFUNDED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id")
    private Invoice invoice;

    @Column(nullable = false, updatable = false)
    private Long branchId;

    @Column(name = "parent_payment_id")
    private Long parentPaymentId;

    @Column(length = 80)
    private String requestKey;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDateTime paymentDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @Column(unique = true, length = 255)
    private String gatewayReference;

    @Column(length = 255)
    private String gatewayReferenceEvidence;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "original_payment_id")
    private Payment originalPayment;

    @Column(length = 500)
    private String refundReason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(nullable = false)
    private boolean isAnomaly;

    @Column(length = 1000)
    private String anomalyReason;

    @Column(columnDefinition = "TEXT")
    private String notes;

    public static Payment create(
            Organization organization,
            Invoice invoice,
            BigDecimal amount,
            PaymentMethod paymentMethod) {
        Payment payment = new Payment();
        payment.organization = organization;
        payment.invoice = invoice;
        payment.amount = amount;
        payment.paymentMethod = paymentMethod;
        payment.status = PaymentStatus.PENDING;
        return payment;
    }

    @PrePersist
    private void setDefaults() {
        if (paymentDate == null) {
            paymentDate = LocalDateTime.now();
        }
        if (status == null) {
            status = PaymentStatus.PENDING;
        }
        if (branchId == null) {
            branchId = invoice == null ? 0L : invoice.getBranchId();
        }
    }
}
