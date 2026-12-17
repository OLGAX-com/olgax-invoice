CREATE TABLE access_invitations (
    token_hash CHAR(64) NOT NULL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    client_id BIGINT,
    email VARCHAR(255) NOT NULL,
    full_name VARCHAR(210) NOT NULL,
    role VARCHAR(20) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    accepted_at DATETIME(6),
    FOREIGN KEY (organization_id) REFERENCES organizations (id),
    FOREIGN KEY (client_id) REFERENCES clients (id),
    INDEX (organization_id, email)
);
