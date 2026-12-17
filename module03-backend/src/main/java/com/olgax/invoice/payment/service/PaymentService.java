package com.olgax.invoice.payment.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import com.olgax.invoice.payment.dto.PaymentRequest;
import com.olgax.invoice.payment.dto.PaymentResponse;
import com.olgax.invoice.payment.entity.Payment;
import com.olgax.invoice.payment.entity.PaymentMethod;
import com.olgax.invoice.payment.entity.MatchStatus;
import com.olgax.invoice.payment.repository.PaymentRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;

    @Transactional
    public PaymentResponse recordPayment(PaymentRequest request) {

        String reference = request.getReference().strip();

        PaymentMethod method = request.getMethod();

        // Normalize legacy bank payment method.
        if (method == PaymentMethod.BANK) {
            method = PaymentMethod.BANK_TRANSFER;
        }

        boolean duplicate;

        if (method == PaymentMethod.BANK_TRANSFER) {

            duplicate = paymentRepository
                    .existsByOrganizationIdAndMethodInAndReferenceIgnoreCase(
                            request.getOrganizationId(),
                            List.of(
                                    PaymentMethod.BANK,
                                    PaymentMethod.BANK_TRANSFER
                            ),
                            reference
                    );

        } else {

            duplicate = paymentRepository
                    .existsByOrganizationIdAndMethodAndReferenceIgnoreCase(
                            request.getOrganizationId(),
                            method,
                            reference
                    );
        }

        if (duplicate) {
            throw new BadRequestException(
                    "A payment with this reference already exists"
            );
        }

        Payment payment = new Payment();

        payment.setOrganizationId(request.getOrganizationId());
        payment.setInvoiceId(request.getInvoiceId());
        payment.setClientId(request.getClientId());
        payment.setAmount(request.getAmount());
        payment.setMethod(method);
        payment.setReference(reference);
        payment.setPaidAt(request.getPaidAt());

        payment.setMatchStatus(MatchStatus.FLAGGED);

        Payment saved = paymentRepository.save(payment);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getAllPayments(
            Long organizationId) {

        return paymentRepository
                .findByOrganizationIdOrderByPaidAtDesc(
                        organizationId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(
            Long id, Long organizationId) {

        Payment payment = paymentRepository
                .findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found"));

        return toResponse(payment);
    }

    private PaymentResponse toResponse(Payment payment) {

        return new PaymentResponse(
                payment.getId(),
                payment.getOrganizationId(),
                payment.getInvoiceId(),
                payment.getClientId(),
                payment.getAmount(),
                payment.getMethod(),
                payment.getReference(),
                payment.getMatchStatus(),
                payment.getPaidAt(),
                payment.getCreatedAt()
        );
    }
}