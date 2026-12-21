package com.logicore.olgax.billing.entity;

import com.logicore.olgax.auth.entity.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * Provides the pricing item entity for the Billing module.
 *
 * @author Olgax development team
 */
@Entity
@Table(name = "pricing_items")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PricingItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal basePrice;

    @Column(length = 50)
    private String unit;

    @Column(nullable = false)
    private boolean isActive = true;

    public static PricingItem create(
            Organization organization, String name, String description, BigDecimal basePrice, String unit) {
        PricingItem item = new PricingItem();
        item.organization = organization;
        item.name = name;
        item.description = description;
        item.basePrice = basePrice;
        item.unit = unit;
        item.isActive = true;
        return item;
    }

}
