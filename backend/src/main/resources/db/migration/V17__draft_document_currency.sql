ALTER TABLE quotations ADD COLUMN currency VARCHAR(3);
ALTER TABLE invoices ADD COLUMN draft_currency VARCHAR(3);

UPDATE quotations q JOIN organizations o ON o.id = q.organization_id
SET q.currency = o.currency;

UPDATE invoices i JOIN organizations o ON o.id = i.organization_id
SET i.draft_currency = COALESCE(i.issued_currency, o.currency);
