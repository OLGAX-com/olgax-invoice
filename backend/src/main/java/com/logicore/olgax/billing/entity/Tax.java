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
 * Provides the tax entity for the Billing module.
 *
 * @author Olgax development team
 */
@Entity
@Table(name = "taxes")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tax {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, precision = 9, scale = 4)
    private BigDecimal rate;

    @Column(nullable = false)
    private boolean isDefault;

    public static Tax create(Organization organization, String name, BigDecimal rate, boolean isDefault) {
        Tax tax = new Tax();
        tax.organization = organization;
        tax.name = name;
        tax.rate = rate;
        tax.isDefault = isDefault;
        return tax;
    }
}
