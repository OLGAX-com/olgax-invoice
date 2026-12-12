
package com.olgax.invoice.payment.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import com.olgax.invoice.payment.dto.RefundRequest;
import com.olgax.invoice.payment.dto.RefundResponse;
import com.olgax.invoice.payment.entity.Payment;
import com.olgax.invoice.payment.entity.Refund;
import com.olgax.invoice.payment.repository.PaymentRepository;
import com.olgax.invoice.payment.repository.RefundRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RefundService {

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    @Transactional
    public RefundResponse createRefund(
            Long paymentId,
            Long organizationId,
            RefundRequest request) {

        Payment payment = paymentRepository
                .findPaymentForUpdate(
                        paymentId, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment not found"));

        BigDecimal totalRefunded =
                refundRepository.getTotalRefundedAmount(
                        paymentId);

        if (totalRefunded == null) {
            totalRefunded = BigDecimal.ZERO;
        }

        BigDecimal remainingAmount =
                payment.getAmount().subtract(totalRefunded);

        if (request.getAmount() == null ||
                request.getAmount().signum() <= 0) {

            throw new BadRequestException(
                    "Refund amount must be greater than zero");
        }

        if (request.getAmount()
                .compareTo(remainingAmount) > 0) {

            throw new BadRequestException(
                    "Refund amount exceeds remaining refundable amount: "
                            + remainingAmount);
        }

        Refund refund = new Refund();

        refund.setPayment(payment);
        refund.setAmount(request.getAmount());
        refund.setReason(request.getReason().strip());

        Refund saved = refundRepository.save(refund);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> getRefunds(
            Long paymentId,
            Long organizationId) {

        paymentRepository
                .findByIdAndOrganizationId(
                        paymentId, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment not found"));

        return refundRepository
                .findByPaymentIdOrderByCreatedAtDesc(
                        paymentId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private RefundResponse toResponse(Refund refund) {

        return new RefundResponse(
                refund.getId(),
                refund.getPayment().getId(),
                refund.getAmount(),
                refund.getReason(),
                refund.getCreatedAt()
        );
    }
}
