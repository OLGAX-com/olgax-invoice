package com.olgax.invoice.payment.service;

import com.olgax.invoice.payment.dto.PaymentRequest;
import com.olgax.invoice.payment.dto.PaymentResponse;
import com.olgax.invoice.payment.entity.Payment;
import com.olgax.invoice.payment.entity.MatchStatus;
import com.olgax.invoice.payment.repository.PaymentRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;

    // 1. Record a new payment
    @Transactional
    public PaymentResponse recordPayment(PaymentRequest request) {

        Payment payment = new Payment();

        payment.setOrganizationId(request.getOrganizationId());
        payment.setInvoiceId(request.getInvoiceId());
        payment.setClientId(request.getClientId());
        payment.setAmount(request.getAmount());
        payment.setMethod(request.getMethod());
        payment.setReference(request.getReference().strip());
        payment.setPaidAt(request.getPaidAt());

        payment.setMatchStatus(MatchStatus.FLAGGED);

        Payment saved = paymentRepository.save(payment);

        return toResponse(saved);
    }

    // 2. Get all payments of an organization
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

    // 4. Convert Entity into Response DTO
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
