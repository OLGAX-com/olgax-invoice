CREATE TABLE receipt_uploads (
    organization_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    filename VARCHAR(100) NOT NULL,
    PRIMARY KEY (organization_id, filename),
    FOREIGN KEY (organization_id, branch_id) REFERENCES branches (organization_id, id),
    FOREIGN KEY (organization_id, user_id) REFERENCES memberships (organization_id, user_id)
);
