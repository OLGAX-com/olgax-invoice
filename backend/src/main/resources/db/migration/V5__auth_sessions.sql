CREATE TABLE auth_sessions (
    id CHAR(36) NOT NULL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    refresh_hash CHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    INDEX (organization_id, user_id),
    FOREIGN KEY (organization_id, user_id) REFERENCES memberships (organization_id, user_id)
);
