
package com.logicore.olgax.payment.entity;

import com.logicore.olgax.common.security.BranchScope;
import org.hibernate.annotations.Filter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bank_slips")
@Filter(
        name = BranchScope.FILTER,
        condition = BranchScope.CONDITION,
        deduceAliasInjectionPoints = false
)
@Getter
@Setter
@NoArgsConstructor
public class BankSlip {

    public enum Status {
        PENDING,
        APPROVED,
        REJECTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long organizationId;

    @Column(nullable = false)
    private Long branchId;

    @Column(nullable = false)
    private Long invoiceId;

    @Column(nullable = false)
    private Long clientId;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Lob
    @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] imageData;

    @Column(precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(length = 255)
    private String paymentReference;

    private LocalDate paymentDate;

    @Column(columnDefinition = "TEXT")
    private String ocrRawText;

    @Column(precision = 5, scale = 4)
    private BigDecimal ocrConfidence;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;

    @Column(unique = true)
    private Long paymentId;

    @Column(length = 1000)
    private String reviewNote;

    private Long reviewedBy;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    private LocalDateTime reviewedAt;

    @PrePersist
    private void initialize() {
        if (uploadedAt == null) {
            uploadedAt = LocalDateTime.now();
        }

        if (status == null) {
            status = Status.PENDING;
        }
    }
}
