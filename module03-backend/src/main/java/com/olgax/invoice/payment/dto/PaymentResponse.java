package com.olgax.invoice.payment.dto;

import com.olgax.invoice.payment.entity.PaymentMethod;
import com.olgax.invoice.payment.entity.MatchStatus;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {

    private Long id;
    private Long organizationId;
    private Long invoiceId;
    private Long clientId;
    private BigDecimal amount;
    private PaymentMethod method;
    private String reference;
    private MatchStatus matchStatus;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
}