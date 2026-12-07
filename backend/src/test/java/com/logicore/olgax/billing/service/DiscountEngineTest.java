package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.billing.entity.Discount;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiscountEngineTest {

    private final DiscountEngine engine = new DiscountEngine();
    private final Organization organization = Organization.create("Olgax", "billing@example.test", null, "USD");

    @Test
    void calculatesFlatAndPercentageDiscounts() {
        BigDecimal subtotal = new BigDecimal("200.00");
        assertEquals(new BigDecimal("25.00"), engine.calculate(
                discount(Discount.DiscountType.FLAT, "25", null), subtotal, 2, LocalDate.now(), false));
        assertEquals(new BigDecimal("30.00"), engine.calculate(
                discount(Discount.DiscountType.PERCENTAGE, "15", null), subtotal, 2, LocalDate.now(), false));
    }

    @Test
    void appliesQuantityAndEarlyPaymentOnlyWhenEligible() {
        BigDecimal subtotal = new BigDecimal("200.00");
        Discount quantityDiscount = discount(Discount.DiscountType.QUANTITY, "10", 5);
        Discount earlyDiscount = discount(Discount.DiscountType.EARLY_PAYMENT, "5", null);

        assertEquals(new BigDecimal("0.00"),
                engine.calculate(quantityDiscount, subtotal, 4, LocalDate.now(), true));
        assertEquals(new BigDecimal("20.00"),
                engine.calculate(quantityDiscount, subtotal, 5, LocalDate.now(), true));
        assertEquals(new BigDecimal("0.00"),
                engine.calculate(earlyDiscount, subtotal, 5, LocalDate.now(), false));
        assertEquals(new BigDecimal("10.00"),
                engine.calculate(earlyDiscount, subtotal, 5, LocalDate.now(), true));
    }

    private Discount discount(Discount.DiscountType type, String value, Integer minimumQuantity) {
        return Discount.create(
                organization, "Test rule", type, new BigDecimal(value), null,
                minimumQuantity, null, null);
    }
}
