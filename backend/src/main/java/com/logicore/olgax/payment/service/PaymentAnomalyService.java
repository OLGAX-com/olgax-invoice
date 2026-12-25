package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.intelligence.entity.NotificationAlert;
import com.logicore.olgax.intelligence.repository.NotificationAlertRepository;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Provides the payment anomaly service service for the Payment module.
 *
 * @author Olgax development team
 */
@Service
public class PaymentAnomalyService {

    private static final List<Payment.PaymentStatus> SETTLED_STATUSES = List.of(
            Payment.PaymentStatus.COMPLETED, Payment.PaymentStatus.PARTIAL);

    private final PaymentRepository paymentRepository;
    private final NotificationAlertRepository alertRepository;

/**
 * Executes the payment anomaly service operation for this service.
 * @param paymentRepository input supplied for the operation
 * @param alertRepository input supplied for the operation
 */
    public PaymentAnomalyService(
            PaymentRepository paymentRepository,
            NotificationAlertRepository alertRepository) {
        this.paymentRepository = paymentRepository;
        this.alertRepository = alertRepository;
    }

/**
 * Executes the evaluate operation for this service.
 * @param payment input supplied for the operation
 * @return the operation result
 */
    public List<String> evaluate(Payment payment) {
        List<String> reasons = new ArrayList<>();
        if (payment.getInvoice() == null) {
            reasons.add("Payment is not linked to an invoice");
            return reasons;
        }

        BigDecimal remaining = payment.getInvoice().getGrandTotal()
                .subtract(payment.getInvoice().getAmountPaid())
                .max(BigDecimal.ZERO);
        if (payment.getAmount().compareTo(remaining) > 0) {
            reasons.add("Payment amount exceeds the invoice's remaining balance");
        }

        String reference = payment.getGatewayReference();

        if (reference == null || reference.isBlank()) {
            reference = payment.getGatewayReferenceEvidence();
        }

        if (reference != null) {
            reference = reference.strip();
        }
        if (reference != null && !reference.isBlank()) {
            boolean duplicate = paymentRepository.existsByOrganizationAndGatewayReferenceValue(
                    payment.getOrganization().getId(), reference, payment.getId());
            if (duplicate) {
                reasons.add("Gateway reference has already been used by this organization");
            }
        }

        switch (payment.getInvoice().getStatus()) {
            case DRAFT -> reasons.add("The linked invoice has not been issued");
            case PAID -> reasons.add("The linked invoice is already paid");
            case CANCELLED -> reasons.add("The linked invoice has been cancelled");
            default -> {
            }
        }

        BigDecimal averageAmount = paymentRepository.averageAmountByOrganizationAndStatusIn(
                payment.getOrganization().getId(), SETTLED_STATUSES).orElse(BigDecimal.ZERO);
        if (averageAmount.signum() > 0
                && payment.getAmount().compareTo(averageAmount.multiply(BigDecimal.valueOf(3))) > 0) {
            reasons.add("Transaction amount is unusually high compared with this organization's average");
        }
        return reasons;
    }

/**
 * Executes the hard stop reasons operation for this service.
 * @param payment input supplied for the operation
 * @return the operation result
 */
    public List<String> hardStopReasons(Payment payment) {
        return evaluate(payment).stream()
                .filter(reason -> !reason.startsWith("Transaction amount is unusually high"))
                .toList();
    }

/**
 * Executes the create alert operation for this service.
 * @param payment input supplied for the operation
 * @param actor input supplied for the operation
 * @param message input supplied for the operation
 */
    public void createAlert(Payment payment, User actor, String message) {
        var alert = NotificationAlert.create(
                payment.getOrganization(),
                actor,
                null,
                NotificationAlert.AlertType.ANOMALY_ALERT,
                "Payment anomaly detected",
                message);
        alert.setInvoice(payment.getInvoice());
        alertRepository.save(alert);
    }
}
