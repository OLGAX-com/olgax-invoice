package com.olgax.invoice.payment.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import com.olgax.invoice.payment.dto.PaymentReminderRequest;
import com.olgax.invoice.payment.entity.PaymentReminder;
import com.olgax.invoice.payment.entity.ReminderStatus;
import com.olgax.invoice.payment.repository.PaymentReminderRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentReminderService {

    private final PaymentReminderRepository repository;

    @Transactional
    public PaymentReminder createReminder(
            PaymentReminderRequest request) {

        PaymentReminder reminder =
                new PaymentReminder();

        reminder.setOrganizationId(
                request.getOrganizationId());

        reminder.setInvoiceId(
                request.getInvoiceId());

        reminder.setClientId(
                request.getClientId());

        reminder.setOutstandingAmount(
                request.getOutstandingAmount());

        reminder.setScheduledAt(
                request.getScheduledAt());

        reminder.setStatus(ReminderStatus.PENDING);

        return repository.save(reminder);
    }

    @Transactional(readOnly = true)
    public List<PaymentReminder> getReminders(
            Long organizationId) {

        return repository
                .findByOrganizationIdOrderByScheduledAtDesc(
                        organizationId);
    }

    @Transactional
    public PaymentReminder cancelReminder(
            Long id, Long organizationId) {

        PaymentReminder reminder = repository
                .findForUpdate(id, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Reminder not found"));

        if (reminder.getStatus() != ReminderStatus.PENDING) {

            throw new BadRequestException(
                    "Only pending reminders can be cancelled");
        }

        reminder.setStatus(ReminderStatus.CANCELLED);

        return repository.save(reminder);
    }

    @Scheduled(fixedDelay = 30000)
    @Transactional
    public void processReminders() {

        LocalDateTime now = LocalDateTime.now();

        List<PaymentReminder> reminders =
                repository.findDueReminders(
                        ReminderStatus.PENDING,
                        now);

        for (PaymentReminder reminder : reminders) {

            String message =
                    "Dear Client, your outstanding payment of "
                            + reminder.getOutstandingAmount()
                            + " for invoice #"
                            + reminder.getInvoiceId()
                            + " is due. Please complete your payment.";

            reminder.setMessage(message);

            reminder.setStatus(
                    ReminderStatus.GENERATED);

            reminder.setGeneratedAt(now);

            repository.save(reminder);
        }
    }
}