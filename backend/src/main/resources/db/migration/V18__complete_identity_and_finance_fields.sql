ALTER TABLE branches
    ADD COLUMN code VARCHAR(50),
    ADD COLUMN address VARCHAR(1000),
    ADD COLUMN phone VARCHAR(50),
    ADD COLUMN timezone VARCHAR(80),
    ADD COLUMN is_default BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN created_at DATETIME(6);

UPDATE branches SET
    is_default = default_branch,
    is_active = active,
    created_at = CURRENT_TIMESTAMP(6);

ALTER TABLE memberships
    ADD COLUMN role VARCHAR(20),
    ADD COLUMN all_branches_access BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';

CREATE TABLE membership_permitted_branches (
    membership_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    PRIMARY KEY (membership_id, branch_id),
    FOREIGN KEY (membership_id) REFERENCES memberships (id)
);

ALTER TABLE access_invitations ADD COLUMN branch_id BIGINT;

ALTER TABLE expenses
    ADD COLUMN approval_status VARCHAR(20) NOT NULL DEFAULT 'NOT_REQUIRED',
    ADD COLUMN payment_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID';

ALTER TABLE invoices
    ADD COLUMN payment_progress VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    ADD COLUMN overdue BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE payments
    ADD COLUMN parent_payment_id BIGINT;
