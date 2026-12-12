
package com.olgax.invoice.payment.dto;

import com.olgax.invoice.payment.entity.MatchStatus;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentMatchingResponse {

    private Long paymentId;
    private Long invoiceId;
    private BigDecimal invoiceAmount;
    private BigDecimal totalPaid;
    private BigDecimal totalRefunded;
    private BigDecimal netPaid;
    private BigDecimal outstandingAmount;
    private MatchStatus matchStatus;
}
