package com.olgax.invoice.payment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bank_slips")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BankSlip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long organizationId;

    @Column(nullable = false)
    private Long invoiceId;

    @Column(nullable = false)
    private Long clientId;

    @Column(precision = 15, scale = 2)
    private BigDecimal amount;

    private String reference;

    private LocalDateTime paidAt;

    @Column(nullable = false)
    private String originalFileName;

    @Column(nullable = false)
    private String storedFileName;

    @Column(columnDefinition = "TEXT")
    private String rawText;

    @Column(precision = 5, scale = 4)
    private BigDecimal ocrConfidence;

    private boolean requiresManualCheck = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BankSlipStatus status;

    private Long paymentId;

    @Column(length = 1000)
    private String reviewNote;

    private LocalDateTime uploadedAt;

    private LocalDateTime reviewedAt;

    @PrePersist
    public void onCreate() {
        uploadedAt = LocalDateTime.now();

        if (status == null) {
            status = BankSlipStatus.PENDING;
        }
    }
}