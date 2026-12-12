package com.olgax.invoice.payment.repository;

import com.olgax.invoice.payment.entity.PaymentReminder;
import com.olgax.invoice.payment.entity.ReminderStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentReminderRepository
        extends JpaRepository<PaymentReminder, Long> {

    List<PaymentReminder>
    findByOrganizationIdOrderByScheduledAtDesc(
            Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r FROM PaymentReminder r
        WHERE r.id = :id
        AND r.organizationId = :organizationId
        """)
    Optional<PaymentReminder> findForUpdate(
            @Param("id") Long id,
            @Param("organizationId") Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r FROM PaymentReminder r
        WHERE r.status = :status
        AND r.scheduledAt <= :time
        """)
    List<PaymentReminder> findDueReminders(
            @Param("status") ReminderStatus status,
            @Param("time") LocalDateTime time);
}