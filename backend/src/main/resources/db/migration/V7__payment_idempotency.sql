ALTER TABLE payments
    ADD COLUMN request_key VARCHAR(80),
    ADD CONSTRAINT uk_payment_invoice_request UNIQUE (invoice_id, request_key);
