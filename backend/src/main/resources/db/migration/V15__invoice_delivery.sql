CREATE TABLE invoice_deliveries (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    invoice_id BIGINT NOT NULL,
    recipient VARCHAR(255),
    status VARCHAR(24) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX (status, id),
    INDEX (invoice_id, id),
    FOREIGN KEY (organization_id, branch_id, invoice_id) REFERENCES invoices (organization_id, branch_id, id)
);
