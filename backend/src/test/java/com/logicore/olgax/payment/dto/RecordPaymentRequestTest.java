package com.logicore.olgax.payment.dto;

import com.logicore.olgax.payment.entity.Payment;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RecordPaymentRequestTest {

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
    void rejectsZeroAmount() {
        RecordPaymentRequest request =
                new RecordPaymentRequest(
                        1L, BigDecimal.ZERO,
                        Payment.PaymentMethod.CASH,
                        null, null);

        assertTrue(validator.validate(request)
                .stream()
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("amount")));
    }

    @Test
    void rejectsNegativeAmount() {
        RecordPaymentRequest request =
                new RecordPaymentRequest(
                        1L, new BigDecimal("-100"),
                        Payment.PaymentMethod.CASH,
                        null, null);

        assertTrue(validator.validate(request)
                .stream()
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("amount")));
    }

    @Test
    void rejectsMissingInvoiceId() {
        RecordPaymentRequest request =
                new RecordPaymentRequest(
                        null, new BigDecimal("100"),
                        Payment.PaymentMethod.CASH,
                        null, null);

        assertTrue(validator.validate(request)
                .stream()
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("invoiceId")));
    }

    @Test
    void rejectsInvalidInvoiceId() {
        RecordPaymentRequest request =
                new RecordPaymentRequest(
                        -1L, new BigDecimal("100"),
                        Payment.PaymentMethod.CASH,
                        null, null);

        assertTrue(validator.validate(request)
                .stream()
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("invoiceId")));
    }

    @Test
    void rejectsMissingPaymentMethod() {
        RecordPaymentRequest request =
                new RecordPaymentRequest(
                        1L, new BigDecimal("100"),
                        null, null, null);

        assertTrue(validator.validate(request)
                .stream()
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("paymentMethod")));
    }

    @Test
    void acceptsValidPaymentRequest() {
        RecordPaymentRequest request =
                new RecordPaymentRequest(
                        1L, new BigDecimal("100"),
                        Payment.PaymentMethod.CASH,
                        null, null);

        assertTrue(validator.validate(request).isEmpty());
    }
}   