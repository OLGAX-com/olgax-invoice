ALTER TABLE memberships
    ADD COLUMN created_at DATETIME(6);

UPDATE memberships
SET created_at = CURRENT_TIMESTAMP(6)
WHERE created_at IS NULL;

ALTER TABLE memberships
    MODIFY created_at DATETIME(6) NOT NULL;

DROP TRIGGER IF EXISTS olgax_default_membership;

DELIMITER //
CREATE TRIGGER olgax_default_membership AFTER INSERT ON users
FOR EACH ROW
BEGIN
    INSERT INTO memberships (
        organization_id, user_id, active, role, all_branches_access, status, created_at
    ) VALUES (
        NEW.organization_id, NEW.id, TRUE, NEW.role, NEW.role = 'ADMIN', 'ACTIVE', CURRENT_TIMESTAMP(6)
    );

    IF NEW.role <> 'CLIENT' THEN
        INSERT INTO membership_branches (organization_id, membership_id, branch_id)
        SELECT membership.organization_id, membership.id, branch.id
        FROM memberships membership
        JOIN branches branch
            ON branch.organization_id = membership.organization_id AND branch.default_branch
        WHERE membership.organization_id = NEW.organization_id AND membership.user_id = NEW.id;
    END IF;
END//
DELIMITER ;
