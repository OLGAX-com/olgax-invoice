ALTER TABLE invoices
    ADD COLUMN issued_at DATETIME(6),
    ADD COLUMN voided_at DATETIME(6),
    ADD COLUMN void_reason VARCHAR(500),
    ADD COLUMN issuer_name VARCHAR(200),
    ADD COLUMN issuer_address VARCHAR(1000),
    ADD COLUMN issuer_email VARCHAR(255),
    ADD COLUMN issuer_tax_id VARCHAR(100),
    ADD COLUMN issuer_bank_details LONGTEXT,
    ADD COLUMN issued_currency VARCHAR(3),
    ADD COLUMN billed_name VARCHAR(200),
    ADD COLUMN billed_email VARCHAR(255),
    ADD COLUMN billed_address VARCHAR(1000),
    ADD COLUMN billed_tax_no VARCHAR(100);

-- Legacy invoices preserve the last available billing details at migration.
-- Their original PDFs were generated from live records.
UPDATE invoices i
JOIN organizations o ON o.id = i.organization_id
JOIN clients c ON c.id = i.client_id AND c.organization_id = i.organization_id
SET i.issued_at = TIMESTAMP(i.issue_date),
    i.issuer_name = o.name, i.issuer_address = o.address, i.issuer_email = o.email,
    i.issuer_tax_id = o.tax_id, i.issuer_bank_details = o.bank_details,
    i.issued_currency = o.currency,
    i.billed_name = c.name, i.billed_email = c.email,
    i.billed_address = c.address, i.billed_tax_no = c.tax_no
WHERE i.status IN ('SENT', 'PARTIALLY_PAID', 'PAID', 'OVERDUE');
