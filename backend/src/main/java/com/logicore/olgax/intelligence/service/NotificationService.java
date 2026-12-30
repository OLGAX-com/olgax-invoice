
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
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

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

            var visible = clientAlerts.stream()
                    .filter(NotificationAlert::isVisibleToClient)
                    .toList();

            unread = visible.stream()
                    .filter(alert -> !alert.isRead())
                    .count();

            alerts = visible.stream()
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
                    .filter(NotificationAlert::isVisibleToClient)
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

    @Scheduled(cron = "0 */15 * * * *", zone = "UTC")
    @Transactional
    public void checkReminders() {

        for (ReminderRule rule : reminderRuleRepository.findAllByEnabledTrue()) {

            String timezone = rule.getOrganization().getTimezone();

            var now = ZonedDateTime.now(
                    timezone == null || timezone.isBlank()
                            ? ZoneOffset.UTC
                            : ZoneId.of(timezone));

            if (now.getHour() != 9) {
                continue;
            }

            long organizationId = rule.getOrganization().getId();

            for (Long invoiceId : invoiceRepository.findOutstandingInvoiceIds(
                    organizationId,
                    List.of(
                            Invoice.InvoiceStatus.SENT,
                            Invoice.InvoiceStatus.PARTIALLY_PAID,
                            Invoice.InvoiceStatus.OVERDUE))) {

                invoiceRepository
                        .findForPaymentByIdAndOrganizationId(
                                invoiceId, organizationId)
                        .ifPresent(invoice ->
                                createReminder(
                                        rule, invoice, now.toLocalDate()));
            }
        }
    }

    private void createReminder(
            ReminderRule rule,
            Invoice invoice,
            LocalDate today) {

        if (invoice.getStatus() == Invoice.InvoiceStatus.DRAFT
                || invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED
                || invoice.getDueDate() == null
                || invoice.getClient() == null
                || invoice.outstanding().signum() <= 0
                || invoice.outstanding().compareTo(
                        rule.getMinimumBalance()) < 0) {
            return;
        }

        long daysUntilDue = ChronoUnit.DAYS.between(
                today, invoice.getDueDate());

        long daysOverdue = -daysUntilDue;

        boolean upcoming = daysUntilDue == rule.getDaysBeforeDue();

        boolean overdue = daysOverdue > 0
                && daysOverdue >= rule.getFirstOverdueAfterDays()
                && (daysOverdue - rule.getFirstOverdueAfterDays())
                % rule.getRepeatEveryDays() == 0;

        var type = NotificationAlert.AlertType.PAYMENT_REMINDER;

        if ((!upcoming && !overdue)
                || alertRepository.existsByInvoiceIdAndReminderDateAndType(
                        invoice.getId(), today, type)) {
            return;
        }

        Client client = invoice.getClient();

        boolean portalRecipient = invoice.isVisibleInPortal()
                && client.getPortalUser() != null
                && client.getPortalUser().isEnabled();

        var alert = NotificationAlert.create(
                rule.getOrganization(),
                null,
                portalRecipient ? client : null,
                type,
                overdue
                        ? "Overdue invoice payment"
                        : "Upcoming invoice payment",
                invoice.getInvoiceNumber()
                        + " has "
                        + invoice.outstanding().toPlainString()
                        + " "
                        + invoice.documentDetails().getIssuedCurrency()
                        + " due on "
                        + invoice.getDueDate()
                        + ".");

        alert.setInvoice(invoice);
        alert.setReminderDate(today);

        alertRepository.save(alert);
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
}
