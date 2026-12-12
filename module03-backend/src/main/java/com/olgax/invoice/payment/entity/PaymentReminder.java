package com.olgax.invoice.payment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payment_reminders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentReminder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long organizationId;

    private Long invoiceId;

    private Long clientId;

    @Column(precision = 15, scale = 2)
    private BigDecimal outstandingAmount;

    private LocalDateTime scheduledAt;

    @Enumerated(EnumType.STRING)
    private ReminderStatus status;

    @Column(length = 1000)
    private String message;

    private LocalDateTime generatedAt;

    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {

        createdAt = LocalDateTime.now();
    }
}