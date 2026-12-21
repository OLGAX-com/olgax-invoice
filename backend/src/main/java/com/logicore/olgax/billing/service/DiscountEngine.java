package com.logicore.olgax.billing.service;

import com.logicore.olgax.billing.entity.Discount;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;

/**
 * Provides the discount engine service for the Billing module.
 *
 * @author Olgax development team
 */
@Service
public class DiscountEngine {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

/**
 * Executes the calculate operation for this service.
 * @param discount input supplied for the operation
 * @param subtotal input supplied for the operation
 * @param totalQuantity input supplied for the operation
 * @param calculationDate input supplied for the operation
 * @param earlyPaymentEligible input supplied for the operation
 * @return the operation result
 */
    public BigDecimal calculate(
            Discount discount,
            BigDecimal subtotal,
            int totalQuantity,
            LocalDate calculationDate,
            boolean earlyPaymentEligible) {
        if (discount == null || !isApplicable(discount, subtotal, totalQuantity, calculationDate, earlyPaymentEligible)) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal amount = switch (discount.getType()) {
            case FLAT -> discount.getValue();
            case PERCENTAGE -> percentage(subtotal, discount.getValue());
            case QUANTITY -> totalQuantity >= discount.getMinQuantity()
                    ? percentage(subtotal, discount.getValue())
                    : BigDecimal.ZERO;
            case EARLY_PAYMENT -> earlyPaymentEligible
                    ? percentage(subtotal, discount.getValue())
                    : BigDecimal.ZERO;
        };
        return amount.min(subtotal).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

/**
 * Executes the recommend best operation for this service.
 * @param discounts input supplied for the operation
 * @param subtotal input supplied for the operation
 * @param totalQuantity input supplied for the operation
 * @param date input supplied for the operation
 * @param earlyPaymentEligible input supplied for the operation
 * @return the operation result
 */
    public BestDiscount recommendBest(
            Collection<Discount> discounts,
            BigDecimal subtotal,
            int totalQuantity,
            LocalDate date,
            boolean earlyPaymentEligible) {
        Discount best = null;
        BigDecimal bestAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (Discount discount : discounts) {
            BigDecimal amount = calculate(discount, subtotal, totalQuantity, date, earlyPaymentEligible);
            if (amount.compareTo(bestAmount) > 0) {
                best = discount;
                bestAmount = amount;
            }
        }
        return new BestDiscount(best, bestAmount);
    }

    private boolean isApplicable(
            Discount discount,
            BigDecimal subtotal,
            int totalQuantity,
            LocalDate date,
            boolean earlyPaymentEligible) {
        if (!discount.isActive()
                || (discount.getValidFrom() != null && date.isBefore(discount.getValidFrom()))
                || (discount.getValidTo() != null && date.isAfter(discount.getValidTo()))
                || (discount.getMinAmount() != null && subtotal.compareTo(discount.getMinAmount()) < 0)) {
            return false;
        }
        return switch (discount.getType()) {
            case FLAT, PERCENTAGE -> true;
            case QUANTITY -> discount.getMinQuantity() != null && totalQuantity >= discount.getMinQuantity();
            case EARLY_PAYMENT -> earlyPaymentEligible;
        };
    }

    private BigDecimal percentage(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    public record BestDiscount(Discount discount, BigDecimal amount) {
    }
}
