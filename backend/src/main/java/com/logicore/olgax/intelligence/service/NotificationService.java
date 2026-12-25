
package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.intelligence.dto.NotificationAlertDto;
import com.logicore.olgax.intelligence.dto.NotificationCenterResponse;
import com.logicore.olgax.intelligence.dto.ReminderRuleDto;
import com.logicore.olgax.intelligence.dto.ReminderRuleRequest;
import com.logicore.olgax.intelligence.entity.NotificationAlert;
import com.logicore.olgax.intelligence.entity.ReminderRule;
import com.logicore.olgax.intelligence.repository.NotificationAlertRepository;
import com.logicore.olgax.intelligence.repository.ReminderRuleRepository;
import com.logicore.olgax.payment.entity.Payment;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private static final BigDecimal DEFAULT_MINIMUM_BALANCE =
            new BigDecimal("0.01");

    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final InvoiceRepository invoiceRepository;
    private final NotificationAlertRepository alertRepository;
    private final ReminderRuleRepository reminderRuleRepository;

    public NotificationService(
            UserRepository userRepository,
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            NotificationAlertRepository alertRepository,
            ReminderRuleRepository reminderRuleRepository) {

        this.userRepository = userRepository;
        this.clientRepository = clientRepository;
        this.invoiceRepository = invoiceRepository;
        this.alertRepository = alertRepository;
        this.reminderRuleRepository = reminderRuleRepository;
    }

    @Transactional(readOnly = true)
    public NotificationCenterResponse list(String email) {

        User actor = getActor(email);
        Long organizationId = actor.getOrganization().getId();

        List<NotificationAlertDto> alerts;
        long unread;

        if (actor.getRole() == RoleType.CLIENT) {

            Client client = getPortalClient(actor);

            List<NotificationAlert> clientAlerts =
                    alertRepository.findAllByOrganizationIdAndClientIdOrderByCreatedAtDesc(
                            organizationId, client.getId());

            unread = alertRepository.countByOrganizationIdAndClientIdAndIsReadFalse(
                    organizationId, client.getId());

            alerts = clientAlerts.stream()
                    .map(NotificationAlertDto::from)
                    .toList();

        } else {

            List<NotificationAlert> userAlerts =
                    alertRepository.findUserAlerts(
                            organizationId, actor.getId());

            unread = alertRepository.countUnreadUserAlerts(
                    organizationId, actor.getId());

            alerts = userAlerts.stream()
                    .map(NotificationAlertDto::from)
                    .toList();
        }

        return new NotificationCenterResponse(unread, alerts);
    }

    @Transactional
    public NotificationAlertDto markRead(String email, Long alertId) {

        User actor = getActor(email);
        Long organizationId = actor.getOrganization().getId();

        NotificationAlert alert;

        if (actor.getRole() == RoleType.CLIENT) {

            Client client = getPortalClient(actor);

            alert = alertRepository.findByIdAndOrganizationIdAndClientId(
                            alertId, organizationId, client.getId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Notification", "id", alertId));

        } else {

            alert = alertRepository.findUserAlert(
                            alertId, organizationId, actor.getId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Notification", "id", alertId));
        }

        alert.setRead(true);

        return NotificationAlertDto.from(alert);
    }

    @Transactional
    public ReminderRuleDto saveReminderRule(
            String email,
            ReminderRuleRequest request) {

        User actor = getActor(email);
        requireReminderManager(actor);

        ReminderRule rule = reminderRuleRepository
                .findByOrganizationId(actor.getOrganization().getId())
                .orElseGet(() -> ReminderRule.create(
                        actor.getOrganization(),
                        request.daysBeforeDue(),
                        request.firstOverdueAfterDays(),
                        request.repeatEveryDays(),
                        request.minimumBalance(),
                        request.enabled()));

        rule.setDaysBeforeDue(request.daysBeforeDue());
        rule.setFirstOverdueAfterDays(request.firstOverdueAfterDays());
        rule.setRepeatEveryDays(request.repeatEveryDays());
        rule.setMinimumBalance(request.minimumBalance());
        rule.setEnabled(request.enabled());

        return ReminderRuleDto.from(
                reminderRuleRepository.save(rule));
    }

    @Transactional(readOnly = true)
    public ReminderRuleDto getReminderRule(String email) {

        User actor = getActor(email);
        requireReminderManager(actor);

        return reminderRuleRepository
                .findByOrganizationId(actor.getOrganization().getId())
                .map(ReminderRuleDto::from)
                .orElseGet(() ->
                        new ReminderRuleDto(
                                3, 1, 7,
                                DEFAULT_MINIMUM_BALANCE,
                                false));
    }

    @Transactional
    public void createPaymentConfirmation(Payment payment) {

        if (payment == null
                || (payment.getStatus() != Payment.PaymentStatus.COMPLETED
                && payment.getStatus() != Payment.PaymentStatus.PARTIAL)) {
            return;
        }

        Invoice invoice = payment.getInvoice();

        if (invoice == null || invoice.getClient() == null) {
            return;
        }

        String title = "Payment received successfully";

        String message = "We have received your payment of "
                + payment.getAmount().toPlainString()
                + " for invoice "
                + invoice.getInvoiceNumber()
                + " via "
                + payment.getPaymentMethod()
                + ".";

        alertRepository.save(
                NotificationAlert.createPaymentConfirmation(
                        payment.getOrganization(),
                        invoice.getClient(),
                        invoice,
                        payment,
                        title,
                        message));
    }

    @Scheduled(cron = "0 0 9 * * *")
    @Transactional
    public void checkReminders() {

        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();

        for (ReminderRule rule :
                reminderRuleRepository.findAllByEnabledTrue()) {

            List<Invoice> invoices =
                    invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(
                            rule.getOrganization().getId());

            Map<Long, ReminderGroup> groups = new LinkedHashMap<>();

            for (Invoice invoice : invoices) {

                if (!isReminderEligible(
                        invoice, rule.getMinimumBalance())) {
                    continue;
                }

                long daysUntilDue =
                        java.time.temporal.ChronoUnit.DAYS.between(
                                today, invoice.getDueDate());

                boolean upcoming =
                        daysUntilDue == rule.getDaysBeforeDue();

                long daysOverdue = -daysUntilDue;

                boolean overdue = daysUntilDue < 0
                        && daysOverdue >= rule.getFirstOverdueAfterDays()
                        && (daysOverdue
                        - rule.getFirstOverdueAfterDays())
                        % rule.getRepeatEveryDays() == 0;

                if (upcoming || overdue) {

                    ReminderGroup group = groups.computeIfAbsent(
                            invoice.getClient().getId(),
                            ignored -> new ReminderGroup(
                                    invoice.getClient(), upcoming));

                    group.upcoming = group.upcoming && upcoming;
                    group.invoices.add(invoice);
                }
            }

            for (ReminderGroup group : groups.values()) {

                boolean duplicateToday =
                        alertRepository
                                .existsByOrganizationIdAndClientIdAndTypeAndCreatedAtAfter(
                                        rule.getOrganization().getId(),
                                        group.client.getId(),
                                        NotificationAlert.AlertType.PAYMENT_REMINDER,
                                        dayStart);

                if (duplicateToday) {
                    continue;
                }

                BigDecimal balance = group.invoices.stream()
                        .map(NotificationService::amountDue)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                String title = group.upcoming
                        ? "Upcoming invoice payment"
                        : "Overdue invoice payment";

                String details = group.invoices.stream()
                        .map(invoice ->
                                invoice.getInvoiceNumber()
                                        + " (" + amountDue(invoice).toPlainString()
                                        + ", due " + invoice.getDueDate() + ")")
                        .reduce((first, second) ->
                                first + "; " + second)
                        .orElse("an outstanding invoice");

                String message = "A balance of "
                        + balance.toPlainString()
                        + " remains due for "
                        + details + ".";

                NotificationAlert alert;

                if (group.invoices.size() == 1) {

                    Invoice invoice = group.invoices.get(0);

                    alert = NotificationAlert.createPaymentReminder(
                            rule.getOrganization(),
                            group.client,
                            invoice,
                            title,
                            message);

                } else {

                    alert = NotificationAlert.create(
                            rule.getOrganization(),
                            null,
                            group.client,
                            NotificationAlert.AlertType.PAYMENT_REMINDER,
                            title,
                            message);
                }

                alertRepository.save(alert);
            }
        }
    }

    private boolean isReminderEligible(
            Invoice invoice,
            BigDecimal minimumBalance) {

        return (invoice.getStatus() == Invoice.InvoiceStatus.SENT
                || invoice.getStatus() == Invoice.InvoiceStatus.PARTIALLY_PAID
                || invoice.getStatus() == Invoice.InvoiceStatus.OVERDUE)
                && amountDue(invoice).compareTo(minimumBalance) >= 0;
    }

    private static BigDecimal amountDue(Invoice invoice) {

        return invoice.getGrandTotal()
                .subtract(invoice.getAmountPaid())
                .max(BigDecimal.ZERO);
    }

    private Client getPortalClient(User actor) {

        return clientRepository.findByPortalUserIdAndOrganizationId(
                        actor.getId(), actor.getOrganization().getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Client portal profile",
                                "userId",
                                actor.getId()));
    }

    private User getActor(String email) {

        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User", "email", email));
    }

    private void requireReminderManager(User actor) {

        if (actor.getRole() != RoleType.ADMIN
                && actor.getRole() != RoleType.MANAGER) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only organization admins and managers can configure reminders");
        }
    }

    private static class ReminderGroup {

        private final Client client;
        private final List<Invoice> invoices = new ArrayList<>();
        private boolean upcoming;

        private ReminderGroup(Client client, boolean upcoming) {
            this.client = client;
            this.upcoming = upcoming;
        }
    }
}
