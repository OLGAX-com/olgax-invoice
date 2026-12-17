ALTER TABLE trusted_devices ADD COLUMN organization_id BIGINT;
UPDATE trusted_devices device JOIN users account ON account.id = device.user_id
SET device.organization_id = account.organization_id;
ALTER TABLE trusted_devices MODIFY organization_id BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_trusted_device_membership FOREIGN KEY (organization_id, user_id)
        REFERENCES memberships (organization_id, user_id);

-- Unmatched sign-in attempts have no known organization or user.
ALTER TABLE login_attempts ADD COLUMN organization_id BIGINT,
    ADD CONSTRAINT fk_login_attempt_membership FOREIGN KEY (organization_id, user_id)
        REFERENCES memberships (organization_id, user_id);
UPDATE login_attempts attempt JOIN users account ON account.id = attempt.user_id
SET attempt.organization_id = account.organization_id;

CREATE TRIGGER olgax_trusted_device_ownership BEFORE INSERT ON trusted_devices
FOR EACH ROW
    SET NEW.organization_id = (SELECT organization_id FROM users WHERE id = NEW.user_id);

CREATE TRIGGER olgax_login_attempt_ownership BEFORE INSERT ON login_attempts
FOR EACH ROW
    SET NEW.organization_id = (SELECT organization_id FROM users WHERE id = NEW.user_id);
