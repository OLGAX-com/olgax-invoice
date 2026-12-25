CREATE TABLE bank_slips (
                            id BIGINT NOT NULL AUTO_INCREMENT,
                            organization_id BIGINT NOT NULL,
                            branch_id BIGINT NOT NULL,
                            invoice_id BIGINT NOT NULL,
                            client_id BIGINT NOT NULL,
                            original_filename VARCHAR(255) NOT NULL,
                            content_type VARCHAR(100) NOT NULL,
                            image_data MEDIUMBLOB NOT NULL,
                            amount DECIMAL(19,4),
                            payment_reference VARCHAR(255),
                            payment_date DATE,
                            ocr_raw_text TEXT,
                            ocr_confidence DECIMAL(5,4),
                            status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                            payment_id BIGINT,
                            review_note VARCHAR(1000),
                            reviewed_by BIGINT,
                            uploaded_at DATETIME(6) NOT NULL,
                            reviewed_at DATETIME(6),
                            PRIMARY KEY (id),
                            UNIQUE KEY uk_bank_slip_payment (payment_id),
                            INDEX idx_bank_slip_org_status
                                (organization_id, status),
                            INDEX idx_bank_slip_invoice
                                (organization_id, invoice_id),
                            CONSTRAINT chk_bank_slip_status
                                CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
) ENGINE=InnoDB;