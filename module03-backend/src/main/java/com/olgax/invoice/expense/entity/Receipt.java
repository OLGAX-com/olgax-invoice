package com.olgax.invoice.expense.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "receipts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Receipt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long organizationId;

    private String originalFileName;

    private String storedFileName;

    @Column(columnDefinition = "TEXT")
    private String rawText;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    private boolean requiresManualCheck;

    private boolean reviewed;

    private Long expenseId;

    private LocalDateTime uploadedAt;

    @PrePersist
    public void onCreate() {
        uploadedAt = LocalDateTime.now();
    }
}