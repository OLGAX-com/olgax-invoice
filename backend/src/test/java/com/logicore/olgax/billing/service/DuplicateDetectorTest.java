package com.logicore.olgax.billing.service;

import com.logicore.olgax.billing.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;

class DuplicateDetectorTest {

    private final DuplicateDetector detector = new DuplicateDetector(mock(InvoiceRepository.class));

    @Test
    void signatureIsStableForEquivalentAmountsAndChangesForDateOrClient() {
        LocalDate date = LocalDate.of(2026, 12, 1);
        String signature = detector.hashSignature(9L, new BigDecimal("125.0000"), date);

        assertEquals(signature, detector.hashSignature(9L, new BigDecimal("125"), date));
        assertNotEquals(signature, detector.hashSignature(10L, new BigDecimal("125"), date));
        assertNotEquals(signature, detector.hashSignature(9L, new BigDecimal("125"), date.plusDays(1)));
    }
}
