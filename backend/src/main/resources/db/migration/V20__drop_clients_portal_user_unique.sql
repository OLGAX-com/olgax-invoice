SET @portal_user_fk = (
    SELECT constraint_name
    FROM information_schema.key_column_usage
    WHERE table_schema = DATABASE()
      AND table_name = 'clients'
      AND column_name = 'portal_user_id'
      AND referenced_table_name IS NOT NULL
    LIMIT 1
);

SET @drop_portal_user_fk_sql = IF(
    @portal_user_fk IS NULL,
    'SELECT 1',
    CONCAT('ALTER TABLE clients DROP FOREIGN KEY `', @portal_user_fk, '`')
);

PREPARE drop_portal_user_fk FROM @drop_portal_user_fk_sql;
EXECUTE drop_portal_user_fk;
DEALLOCATE PREPARE drop_portal_user_fk;

SET @portal_user_unique_index = (
    SELECT index_name
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'clients'
      AND column_name = 'portal_user_id'
      AND non_unique = 0
    LIMIT 1
);

SET @drop_portal_user_unique_sql = IF(
    @portal_user_unique_index IS NULL,
    'SELECT 1',
    CONCAT('ALTER TABLE clients DROP INDEX `', @portal_user_unique_index, '`')
);

PREPARE drop_portal_user_unique FROM @drop_portal_user_unique_sql;
EXECUTE drop_portal_user_unique;
DEALLOCATE PREPARE drop_portal_user_unique;

ALTER TABLE clients
    ADD CONSTRAINT fk_clients_portal_user
    FOREIGN KEY (portal_user_id) REFERENCES users(id);
