-- Existing rows belong to the branch of their parent, or their organization's default branch.
ALTER TABLE quotations ADD COLUMN branch_id BIGINT;
UPDATE quotations record JOIN branches branch
    ON branch.organization_id = record.organization_id AND branch.default_branch
SET record.branch_id = branch.id
WHERE record.branch_id IS NULL;
ALTER TABLE quotations MODIFY branch_id BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_quotations_branch FOREIGN KEY (organization_id, branch_id)
        REFERENCES branches (organization_id, id);
ALTER TABLE quotations ADD UNIQUE (organization_id, branch_id, id);

ALTER TABLE invoices ADD COLUMN branch_id BIGINT;
UPDATE invoices record JOIN quotations parent ON parent.id = record.quotation_id
SET record.branch_id = parent.branch_id
WHERE record.organization_id = parent.organization_id;
UPDATE invoices record JOIN branches branch
    ON branch.organization_id = record.organization_id AND branch.default_branch
SET record.branch_id = branch.id
WHERE record.branch_id IS NULL AND record.quotation_id IS NULL;
ALTER TABLE invoices MODIFY branch_id BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_invoices_branch FOREIGN KEY (organization_id, branch_id)
        REFERENCES branches (organization_id, id);
ALTER TABLE invoices ADD UNIQUE (organization_id, branch_id, id);
ALTER TABLE invoices ADD CONSTRAINT fk_invoices_parent_scope
    FOREIGN KEY (organization_id, branch_id, quotation_id)
    REFERENCES quotations (organization_id, branch_id, id);

ALTER TABLE expenses ADD COLUMN branch_id BIGINT;
UPDATE expenses record JOIN branches branch
    ON branch.organization_id = record.organization_id AND branch.default_branch
SET record.branch_id = branch.id
WHERE record.branch_id IS NULL;
ALTER TABLE expenses MODIFY branch_id BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_expenses_branch FOREIGN KEY (organization_id, branch_id)
        REFERENCES branches (organization_id, id);

ALTER TABLE payments ADD COLUMN branch_id BIGINT;
UPDATE payments record JOIN invoices parent ON parent.id = record.invoice_id
SET record.branch_id = parent.branch_id
WHERE record.organization_id = parent.organization_id;
UPDATE payments record JOIN branches branch
    ON branch.organization_id = record.organization_id AND branch.default_branch
SET record.branch_id = branch.id
WHERE record.branch_id IS NULL AND record.invoice_id IS NULL;
ALTER TABLE payments MODIFY branch_id BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_payments_branch FOREIGN KEY (organization_id, branch_id)
        REFERENCES branches (organization_id, id);
ALTER TABLE payments ADD CONSTRAINT fk_payments_parent_scope
    FOREIGN KEY (organization_id, branch_id, invoice_id)
    REFERENCES invoices (organization_id, branch_id, id);

ALTER TABLE notification_alerts ADD COLUMN branch_id BIGINT;
UPDATE notification_alerts record JOIN branches branch
    ON branch.organization_id = record.organization_id AND branch.default_branch
SET record.branch_id = branch.id
WHERE record.branch_id IS NULL;
ALTER TABLE notification_alerts MODIFY branch_id BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_notification_alerts_branch FOREIGN KEY (organization_id, branch_id)
        REFERENCES branches (organization_id, id);

ALTER TABLE invoice_items ADD COLUMN organization_id BIGINT;
ALTER TABLE invoice_items ADD COLUMN branch_id BIGINT;
UPDATE invoice_items record JOIN invoices parent ON parent.id = record.invoice_id
SET record.organization_id = parent.organization_id, record.branch_id = parent.branch_id;
ALTER TABLE invoice_items MODIFY organization_id BIGINT NOT NULL DEFAULT 0;
ALTER TABLE invoice_items MODIFY branch_id BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_invoice_items_branch FOREIGN KEY (organization_id, branch_id)
        REFERENCES branches (organization_id, id);
ALTER TABLE invoice_items ADD CONSTRAINT fk_invoice_items_parent_scope
    FOREIGN KEY (organization_id, branch_id, invoice_id)
    REFERENCES invoices (organization_id, branch_id, id);

ALTER TABLE quotation_items ADD COLUMN organization_id BIGINT;
ALTER TABLE quotation_items ADD COLUMN branch_id BIGINT;
UPDATE quotation_items record JOIN quotations parent ON parent.id = record.quotation_id
SET record.organization_id = parent.organization_id, record.branch_id = parent.branch_id;
ALTER TABLE quotation_items MODIFY organization_id BIGINT NOT NULL DEFAULT 0;
ALTER TABLE quotation_items MODIFY branch_id BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_quotation_items_branch FOREIGN KEY (organization_id, branch_id)
        REFERENCES branches (organization_id, id);
ALTER TABLE quotation_items ADD CONSTRAINT fk_quotation_items_parent_scope
    FOREIGN KEY (organization_id, branch_id, quotation_id)
    REFERENCES quotations (organization_id, branch_id, id);

DELIMITER //
CREATE TRIGGER olgax_quotations_ownership BEFORE INSERT ON quotations
FOR EACH ROW
BEGIN
    IF NEW.branch_id = 0 THEN
        SET NEW.branch_id = (SELECT id FROM branches
            WHERE organization_id = NEW.organization_id AND default_branch);
    END IF;
END//

CREATE TRIGGER olgax_invoices_ownership BEFORE INSERT ON invoices
FOR EACH ROW
BEGIN
    IF NEW.branch_id = 0 THEN
        IF NEW.quotation_id IS NOT NULL THEN
            SET NEW.branch_id = (SELECT branch_id FROM quotations
                WHERE id = NEW.quotation_id AND organization_id = NEW.organization_id);
        ELSE
            SET NEW.branch_id = (SELECT id FROM branches
                WHERE organization_id = NEW.organization_id AND default_branch);
        END IF;
    END IF;
END//

CREATE TRIGGER olgax_expenses_ownership BEFORE INSERT ON expenses
FOR EACH ROW
BEGIN
    IF NEW.branch_id = 0 THEN
        SET NEW.branch_id = (SELECT id FROM branches
            WHERE organization_id = NEW.organization_id AND default_branch);
    END IF;
END//

CREATE TRIGGER olgax_payments_ownership BEFORE INSERT ON payments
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

CREATE TRIGGER olgax_notification_alerts_ownership BEFORE INSERT ON notification_alerts
FOR EACH ROW
BEGIN
    IF NEW.branch_id = 0 THEN
        SET NEW.branch_id = (SELECT id FROM branches
            WHERE organization_id = NEW.organization_id AND default_branch);
    END IF;
END//

CREATE TRIGGER olgax_invoice_items_ownership BEFORE INSERT ON invoice_items
FOR EACH ROW
BEGIN
    SET NEW.organization_id = (SELECT organization_id FROM invoices WHERE id = NEW.invoice_id);
    SET NEW.branch_id = (SELECT branch_id FROM invoices WHERE id = NEW.invoice_id);
END//

CREATE TRIGGER olgax_quotation_items_ownership BEFORE INSERT ON quotation_items
FOR EACH ROW
BEGIN
    SET NEW.organization_id = (SELECT organization_id FROM quotations WHERE id = NEW.quotation_id);
    SET NEW.branch_id = (SELECT branch_id FROM quotations WHERE id = NEW.quotation_id);
END//

DELIMITER ;
