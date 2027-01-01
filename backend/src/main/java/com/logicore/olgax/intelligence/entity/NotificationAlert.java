
package com.logicore.olgax.intelligence.entity;

import com.logicore.olgax.common.security.BranchScope;
import org.hibernate.annotations.Filter;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.payment.entity.Payment;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Filter(name = BranchScope.FILTER, condition = BranchScope.CONDITION, deduceAliasInjectionPoints = false)
@Table(name = "notification_alerts")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationAlert {

    public enum AlertType {
        PAYMENT_REMINDER,
        PAYMENT_CONFIRMED,
        SECURITY_ALERT,
        ANOMALY_ALERT,
        INVOICE_SENT,
        QUOTATION_SENT,
        QUOTATION_DECISION
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id")
    private Invoice invoice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    private LocalDate reminderDate;

    public boolean isVisibleToClient() {
        if (client == null) {
            return user != null && user.getRole() == com.logicore.olgax.auth.entity.RoleType.CLIENT;
        }
        if (user != null && (client.getPortalUser() == null
                || !client.getPortalUser().getId().equals(user.getId()))) {
            return false;
        }
        return invoice == null || (invoice.isVisibleInPortal()
                && client.getId().equals(invoice.getClient().getId()));
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AlertType type;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false)
    private boolean isRead;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static NotificationAlert create(
            Organization organization,
            User user,
            Client client,
            AlertType type,
            String title,
            String message) {

        NotificationAlert alert = new NotificationAlert();
        alert.organization = organization;
        alert.user = user;
        alert.client = client;
        alert.type = type;
        alert.title = title;
        alert.message = message;
        alert.isRead = false;
        return alert;
    }

    public static NotificationAlert createPaymentConfirmation(
            Organization organization,
            Client client,
            Invoice invoice,
            Payment payment,
            String title,
            String message) {

        NotificationAlert alert = create(
                organization,
                null,
                client,
                AlertType.PAYMENT_CONFIRMED,
                title,
                message);

        alert.invoice = invoice;
        alert.payment = payment;

        return alert;
    }

    public static NotificationAlert createPaymentReminder(
            Organization organization,
            Client client,
            Invoice invoice,
            String title,
            String message) {

        NotificationAlert alert = create(
                organization,
                null,
                client,
                AlertType.PAYMENT_REMINDER,
                title,
                message);

        alert.invoice = invoice;

        return alert;
    }

    @PrePersist
    private void setCreatedAt() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
