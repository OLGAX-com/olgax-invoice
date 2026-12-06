package com.olgax.invoice.payment.service;

import com.olgax.invoice.payment.dto.PaymentRequest;
import com.olgax.invoice.payment.dto.PaymentResponse;
import com.olgax.invoice.payment.entity.Payment;
import com.olgax.invoice.payment.entity.MatchStatus;
import com.olgax.invoice.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;

    @Transactional
    public PaymentResponse recordPayment(PaymentRequest request) {

        Payment payment = new Payment();

        payment.setOrganizationId(request.getOrganizationId());
        payment.setInvoiceId(request.getInvoiceId());
        payment.setClientId(request.getClientId());
        payment.setAmount(request.getAmount());
        payment.setMethod(request.getMethod());
        payment.setReference(request.getReference());
        payment.setPaidAt(request.getPaidAt());

        // Payment needs verification
        payment.setMatchStatus(MatchStatus.FLAGGED);

        Payment saved = paymentRepository.save(payment);

        return new PaymentResponse(
                saved.getId(),
                saved.getOrganizationId(),
                saved.getInvoiceId(),
                saved.getClientId(),
                saved.getAmount(),
                saved.getMethod(),
                saved.getReference(),
                saved.getMatchStatus(),
                saved.getPaidAt(),
                saved.getCreatedAt()
        );
    }
}