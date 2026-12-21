package com.logicore.olgax.billing.entity;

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
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Provides the discount entity for the Billing module.
 *
 * @author Olgax development team
 */
@Entity
@Table(name = "discounts")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Discount {

    public enum DiscountType {
        FLAT,
        PERCENTAGE,
        QUANTITY,
        EARLY_PAYMENT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DiscountType type;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal value;

    @Column(precision = 19, scale = 4)
    private BigDecimal minAmount;

    private Integer minQuantity;

    private LocalDate validFrom;

    private LocalDate validTo;

    @Column(nullable = false)
    private boolean isActive = true;

    public static Discount create(
            Organization organization,
            String name,
            DiscountType type,
            BigDecimal value,
            BigDecimal minAmount,
            Integer minQuantity,
            LocalDate validFrom,
            LocalDate validTo) {
        Discount discount = new Discount();
        discount.organization = organization;
        discount.name = name;
        discount.type = type;
        discount.value = value;
        discount.minAmount = minAmount;
        discount.minQuantity = minQuantity;
        discount.validFrom = validFrom;
        discount.validTo = validTo;
        discount.isActive = true;
        return discount;
    }
}
