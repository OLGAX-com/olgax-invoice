ALTER TABLE expenses ADD COLUMN paid_on DATE, ADD COLUMN currency VARCHAR(3);

UPDATE expenses e JOIN organizations o ON o.id = e.organization_id
SET e.paid_on = e.expense_date, e.currency = o.currency;
