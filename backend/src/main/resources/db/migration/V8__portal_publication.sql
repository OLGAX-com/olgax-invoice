ALTER TABLE invoices ADD COLUMN published_at DATETIME(6);

-- Preserve visibility for issued invoices already available to verified portal accounts.
UPDATE invoices i
JOIN clients c ON c.id = i.client_id AND c.organization_id = i.organization_id
JOIN users u ON u.id = c.portal_user_id AND u.organization_id = i.organization_id
SET i.published_at = i.issued_at
WHERE i.issued_at IS NOT NULL AND i.voided_at IS NULL AND u.email_verified = 1;

ALTER TABLE notification_alerts
    ADD COLUMN invoice_id BIGINT,
    ADD COLUMN reminder_date DATE,
    ADD CONSTRAINT fk_alert_invoice_scope FOREIGN KEY (organization_id, branch_id, invoice_id)
        REFERENCES invoices (organization_id, branch_id, id),
    ADD CONSTRAINT uk_alert_invoice_reminder UNIQUE (invoice_id, reminder_date, type);

DROP TRIGGER olgax_notification_alerts_ownership;
DELIMITER //
CREATE TRIGGER olgax_notification_alerts_ownership BEFORE INSERT ON notification_alerts
FOR EACH ROW
BEGIN
    IF NEW.branch_id = 0 THEN
        IF NEW.invoice_id IS NOT NULL THEN
            SET NEW.branch_id = (SELECT branch_id FROM invoices
                WHERE id = NEW.invoice_id AND organization_id = NEW.organization_id);
        ELSE
            SET NEW.branch_id = (SELECT id FROM branches
                WHERE organization_id = NEW.organization_id AND default_branch);
        END IF;
    END IF;
END//
DELIMITER ;
