package com.logicore.olgax.billing.entity;

import com.logicore.olgax.common.security.BranchScope;
import org.hibernate.annotations.Filter;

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
 * Provides the quotation item entity for the Billing module.
 *
 * @author Olgax development team
 */
@Entity
@Filter(name = BranchScope.FILTER, condition = BranchScope.CONDITION, deduceAliasInjectionPoints = false)
@Table(name = "quotation_items")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class QuotationItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quotation_id", nullable = false)
    private Quotation quotation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pricing_item_id")
    private PricingItem pricingItem;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal lineTotal;

    public static QuotationItem create(
            Quotation quotation, PricingItem pricingItem, String description, int quantity, BigDecimal unitPrice) {
        QuotationItem item = new QuotationItem();
        item.quotation = quotation;
        item.pricingItem = pricingItem;
        item.description = description;
        item.quantity = quantity;
        item.unitPrice = unitPrice;
        item.lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
        return item;
    }
}
