package com.logicore.olgax.payment.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RefundRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void rejectsZeroRefundAmount() {
        RefundRequest request =
                new RefundRequest("Customer return", BigDecimal.ZERO);

        assertInvalidField(request, "refundAmount");
    }

    @Test
    void rejectsNegativeRefundAmount() {
        RefundRequest request =
                new RefundRequest("Customer return", new BigDecimal("-100"));

        assertInvalidField(request, "refundAmount");
    }

    @Test
    void rejectsMissingRefundAmount() {
        RefundRequest request =
                new RefundRequest("Customer return", null);

        assertInvalidField(request, "refundAmount");
    }

    @Test
    void rejectsEmptyRefundReason() {
        RefundRequest request =
                new RefundRequest("", new BigDecimal("100"));

        assertInvalidField(request, "reason");
    }

    @Test
    void rejectsMissingRefundReason() {
        RefundRequest request =
                new RefundRequest(null, new BigDecimal("100"));

        assertInvalidField(request, "reason");
    }

    @Test
    void rejectsLongRefundReason() {
        RefundRequest request =
                new RefundRequest("A".repeat(501), new BigDecimal("100"));

        assertInvalidField(request, "reason");
    }

    @Test
    void rejectsInvalidDecimalPrecision() {
        RefundRequest request =
                new RefundRequest("Customer return", new BigDecimal("100.12345"));

        assertInvalidField(request, "refundAmount");
    }

    @Test
    void acceptsValidRefundRequest() {
        RefundRequest request =
                new RefundRequest("Customer return", new BigDecimal("100.00"));

        assertTrue(validator.validate(request).isEmpty());
    }

    private void assertInvalidField(RefundRequest request, String field) {
        assertTrue(validator.validate(request)
                .stream()
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals(field)));
    }
}