
package com.olgax.invoice.payment.service;

import com.olgax.invoice.payment.dto.PaymentAnomalyResponse;
import com.olgax.invoice.payment.entity.Payment;
import com.olgax.invoice.payment.entity.MatchStatus;
import com.olgax.invoice.payment.repository.PaymentRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PaymentAnomalyService {

    private final PaymentRepository paymentRepository;

    @Transactional(readOnly = true)
    public List<PaymentAnomalyResponse> detectAnomalies(
            Long organizationId) {

        List<Payment> payments = paymentRepository
                .findByOrganizationIdOrderByPaidAtDesc(
                        organizationId);

        List<PaymentAnomalyResponse> anomalies =
                new ArrayList<>();

        Map<String, Integer> referenceCounts =
                new HashMap<>();

        // Count payment references
        for (Payment payment : payments) {

            String reference = payment.getReference();

            if (reference != null && !reference.isBlank()) {

                referenceCounts.merge(
                        reference.strip(), 1, Integer::sum);
            }
        }

        for (Payment payment : payments) {

            String reference = payment.getReference();

            // Rule 1: Duplicate reference
            if (reference != null &&
                    referenceCounts.getOrDefault(
                            reference.strip(), 0) > 1) {

                anomalies.add(createAnomaly(
                        payment,
                        "DUPLICATE_REFERENCE",
                        "HIGH",
                        "Multiple payments have the same reference"));
            }

            // Rule 2: Missing invoice
            if (payment.getInvoiceId() == null) {

                anomalies.add(createAnomaly(
                        payment,
                        "UNLINKED_PAYMENT",
                        "MEDIUM",
                        "Payment is not linked to an invoice"));
            }

            // Rule 3: Unverified payment
            if (payment.getMatchStatus() == MatchStatus.FLAGGED) {

                anomalies.add(createAnomaly(
                        payment,
                        "UNVERIFIED_PAYMENT",
                        "LOW",
                        "Payment requires verification"));
            }
        }

        return anomalies;
    }

    private PaymentAnomalyResponse createAnomaly(
            Payment payment,
            String type,
            String severity,
            String description) {

        return new PaymentAnomalyResponse(
                payment.getId(),
                payment.getInvoiceId(),
                payment.getAmount(),
                payment.getReference(),
                type,
                severity,
                description
        );
    }
}
