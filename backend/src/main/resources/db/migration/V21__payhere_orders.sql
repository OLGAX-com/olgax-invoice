ALTER TABLE payments
    MODIFY COLUMN payment_method
    ENUM ('CASH', 'BANK_TRANSFER', 'STRIPE', 'PAYPAL', 'PAYHERE')
    NOT NULL;

CREATE TABLE payhere_orders (
                                id BIGINT NOT NULL AUTO_INCREMENT,
                                order_id VARCHAR(100) NOT NULL,
                                organization_id BIGINT NOT NULL,
                                branch_id BIGINT NOT NULL,
                                invoice_id BIGINT NOT NULL,
                                client_id BIGINT NOT NULL,
                                amount DECIMAL(19,4) NOT NULL,
                                currency VARCHAR(3) NOT NULL,
                                status ENUM (
                                               'PENDING',
                                               'SUCCESS',
                                               'FAILED',
                                               'CANCELLED',
                                               'RECONCILIATION_REQUIRED'
                                ) NOT NULL DEFAULT 'PENDING',
                                gateway_payment_id VARCHAR(255),
                                payment_id BIGINT,
                                created_at DATETIME(6) NOT NULL,
                                updated_at DATETIME(6) NOT NULL,

                                PRIMARY KEY (id),
                                UNIQUE KEY uk_payhere_order_id (order_id),
                                UNIQUE KEY uk_payhere_gateway_payment (gateway_payment_id),
                                UNIQUE KEY uk_payhere_payment (payment_id),

                                INDEX idx_payhere_org_invoice (
        organization_id, invoice_id
    ),

                                INDEX idx_payhere_org_client (
        organization_id, client_id
    )
) ENGINE=InnoDB;