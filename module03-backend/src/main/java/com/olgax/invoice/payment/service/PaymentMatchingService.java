
package com.olgax.invoice.payment.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import com.olgax.invoice.payment.dto.PaymentMatchingRequest;
import com.olgax.invoice.payment.dto.PaymentMatchingResponse;
import com.olgax.invoice.payment.entity.MatchStatus;
import com.olgax.invoice.payment.entity.Payment;
import com.olgax.invoice.payment.repository.PaymentRepository;
import com.olgax.invoice.payment.repository.RefundRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentMatchingService {

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    @Transactional
    public PaymentMatchingResponse matchPayment(
            Long paymentId,
            Long organizationId,
            PaymentMatchingRequest request) {

        Payment payment = paymentRepository
                .findPaymentForUpdate(
                        paymentId, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment not found"));

        if (payment.getInvoiceId() != null &&
                !payment.getInvoiceId().equals(
                        request.getInvoiceId())) {

            throw new BadRequestException(
                    "Payment belongs to a different invoice");
        }

        payment.setInvoiceId(request.getInvoiceId());

        paymentRepository.saveAndFlush(payment);

        List<Payment> payments = paymentRepository
                .findByOrganizationIdAndInvoiceId(
                        organizationId,
                        request.getInvoiceId());

        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalRefunded = BigDecimal.ZERO;

        for (Payment item : payments) {

            totalPaid = totalPaid.add(item.getAmount());

            BigDecimal refunded = refundRepository
                    .getTotalRefundedAmount(item.getId());

            if (refunded != null) {
                totalRefunded =
                        totalRefunded.add(refunded);
            }
        }

        BigDecimal netPaid =
                totalPaid.subtract(totalRefunded);

        BigDecimal invoiceAmount =
                request.getInvoiceAmount();

        BigDecimal outstanding =
                invoiceAmount.subtract(netPaid)
                        .max(BigDecimal.ZERO);

        MatchStatus status;

        int comparison =
                netPaid.compareTo(invoiceAmount);

        if (comparison == 0) {
            status = MatchStatus.MATCHED;

        } else if (comparison < 0) {
            status = MatchStatus.PARTIAL;

        } else {
            status = MatchStatus.MISMATCH;
        }

        payment.setMatchStatus(status);

        paymentRepository.save(payment);

        return new PaymentMatchingResponse(
                payment.getId(),
                request.getInvoiceId(),
                invoiceAmount,
                totalPaid,
                totalRefunded,
                netPaid,
                outstanding,
                status
        );
    }
}
