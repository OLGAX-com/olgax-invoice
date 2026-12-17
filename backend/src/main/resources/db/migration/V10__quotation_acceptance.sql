ALTER TABLE quotations
    ADD COLUMN accepted_at DATETIME(6),
    ADD COLUMN accepted_by_user_id BIGINT,
    ADD COLUMN acceptance_evidence VARCHAR(500),
    ADD COLUMN selected_tax_id BIGINT,
    ADD COLUMN selected_discount_id BIGINT,
    ADD CONSTRAINT fk_quotation_acceptor FOREIGN KEY (organization_id, accepted_by_user_id)
        REFERENCES memberships (organization_id, user_id);
