-- Adds token_version used for session invalidation (logout-all / refresh rotation).
-- Existing rows need a default because the column is NOT NULL; without it Hibernate's
-- ddl-auto=update fails with "column token_version of relation users contains null values".
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS token_version integer NOT NULL DEFAULT 1;
