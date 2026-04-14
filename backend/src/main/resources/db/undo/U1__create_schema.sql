-- U1__create_schema.sql  (Manual Undo for V1__create_schema.sql)
-- ─────────────────────────────────────────────────────────────────────────────
-- Drops all objects created by V1 in the reverse dependency order:
--   tasks → projects → users (leaf tables first, root tables last).
-- Indexes are dropped automatically by PostgreSQL when their table is dropped.
--
-- NOTE: Flyway Community Edition does not support automatic undo migrations.
-- Run this script manually against the target database when a full schema
-- rollback is needed:
--
--   psql $DB_URL -f undo/U1__create_schema.sql
--
-- CAUTION: This is a destructive operation. All data will be lost.
-- Ensure you have a backup before executing on non-development databases.
-- ─────────────────────────────────────────────────────────────────────────────

-- Drop tables in reverse FK dependency order (most-dependent first)
DROP TABLE IF EXISTS tasks    CASCADE;
DROP TABLE IF EXISTS projects CASCADE;
DROP TABLE IF EXISTS users    CASCADE;
