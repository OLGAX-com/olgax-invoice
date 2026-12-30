ALTER TABLE notification_alerts
    ADD COLUMN payment_id BIGINT NULL,
    ADD CONSTRAINT fk_notification_alert_payment
        FOREIGN KEY (payment_id) REFERENCES payments (id);
