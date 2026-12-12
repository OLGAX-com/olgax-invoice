
package com.olgax.invoice.payment.dto;

import lombok.*;
import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentAnomalyResponse {

    private Long paymentId;
    private Long invoiceId;
    private BigDecimal amount;
    private String reference;
    private String anomalyType;
    private String severity;
    private String description;
}
