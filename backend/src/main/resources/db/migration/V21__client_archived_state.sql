ALTER TABLE clients ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE clients SET archived = (active = FALSE);
