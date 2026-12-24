CREATE TABLE branches (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    default_branch BOOLEAN NOT NULL DEFAULT FALSE,
    default_organization_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN default_branch THEN organization_id ELSE NULL END) STORED UNIQUE,
    UNIQUE (organization_id, id),
    FOREIGN KEY (organization_id) REFERENCES organizations (id)
);

CREATE TABLE memberships (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (organization_id, user_id),
    UNIQUE (organization_id, id),
    FOREIGN KEY (organization_id) REFERENCES organizations (id),
    FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE membership_branches (
    organization_id BIGINT NOT NULL,
    membership_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    PRIMARY KEY (membership_id, branch_id),
    FOREIGN KEY (organization_id, membership_id) REFERENCES memberships (organization_id, id),
    FOREIGN KEY (organization_id, branch_id) REFERENCES branches (organization_id, id)
);

INSERT INTO branches (organization_id, name, default_branch)
SELECT id, 'Default branch', TRUE FROM organizations;

INSERT INTO memberships (organization_id, user_id)
SELECT organization_id, id FROM users;

INSERT INTO membership_branches (organization_id, membership_id, branch_id)
SELECT m.organization_id, m.id, b.id FROM memberships m
JOIN branches b ON b.organization_id = m.organization_id AND b.default_branch
JOIN users u ON u.id = m.user_id AND u.role <> 'CLIENT';

CREATE TRIGGER olgax_default_branch AFTER INSERT ON organizations
FOR EACH ROW
    INSERT INTO branches (organization_id, name, default_branch)
    VALUES (NEW.id, 'Default branch', TRUE);

DELIMITER //
CREATE TRIGGER olgax_default_membership AFTER INSERT ON users
FOR EACH ROW
BEGIN
    INSERT INTO memberships (organization_id, user_id)
    VALUES (NEW.organization_id, NEW.id);

    IF NEW.role <> 'CLIENT' THEN
        INSERT INTO membership_branches (organization_id, membership_id, branch_id)
        SELECT m.organization_id, m.id, b.id FROM memberships m
        JOIN branches b ON b.organization_id = m.organization_id AND b.default_branch
        WHERE m.organization_id = NEW.organization_id AND m.user_id = NEW.id;
    END IF;
END//
DELIMITER ;
