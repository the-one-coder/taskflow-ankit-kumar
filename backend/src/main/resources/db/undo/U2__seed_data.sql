-- U2__seed_data.sql  (Manual Undo for V2__seed_data.sql)
-- ─────────────────────────────────────────────────────────────────────────────
-- Removes all seed rows inserted by V2. Runs in the correct dependency order:
-- tasks first (FK to projects), then projects (FK to users), then users.
--
-- NOTE: Flyway Community Edition does not support automatic undo migrations.
-- Run this script manually against the target database when a rollback of
-- the V2 seed data is needed:
--
--   psql $DB_URL -f undo/U2__seed_data.sql
-- ─────────────────────────────────────────────────────────────────────────────

DELETE FROM tasks
WHERE id IN (
    'c0000000-0000-0000-0000-000000000001',
    'c0000000-0000-0000-0000-000000000002',
    'c0000000-0000-0000-0000-000000000003'
);

DELETE FROM projects
WHERE id = 'b0000000-0000-0000-0000-000000000001';

DELETE FROM users
WHERE id = 'a0000000-0000-0000-0000-000000000001';
