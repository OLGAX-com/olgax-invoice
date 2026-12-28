package com.logicore.olgax.payment.entity;

import com.logicore.olgax.common.security.BranchScope;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Filter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payhere_orders")
@Filter(
        name = BranchScope.FILTER,
        condition = BranchScope.CONDITION,
        deduceAliasInjectionPoints = false
)
@Getter
@Setter
public class PayHereOrder {

    public enum Status {
        PENDING,
        SUCCESS,
        FAILED,
        CANCELLED,
        RECONCILIATION_REQUIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String orderId;

    @Column(nullable = false)
    private Long organizationId;

    @Column(nullable = false)
    private Long branchId;

    @Column(nullable = false)
    private Long invoiceId;

    @Column(nullable = false)
    private Long clientId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Status status = Status.PENDING;

    @Column(unique = true, length = 255)
    private String gatewayPaymentId;

    @Column(unique = true)
    private Long paymentId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    private void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;

        if (status == null) {
            status = Status.PENDING;
        }
    }

    @PreUpdate
    private void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}