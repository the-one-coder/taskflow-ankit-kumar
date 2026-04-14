-- V2__seed_data.sql
-- Seed: 1 user (thepoorcoder@example.com / Letmerelax), 1 project, 3 tasks with different statuses.
-- Uses pgcrypto for BCrypt hashing at cost 12 — compatible with Spring's BCryptPasswordEncoder.
--
-- NOTE: credentials match the test credentials documented in the README:
--   Email:    thepoorcoder@example.com
--   Password: Letmerelax

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Seed user
INSERT INTO users (id, name, email, password) VALUES (
    'a0000000-0000-0000-0000-000000000001',
    'thepoorcoder',
    'thepoorcoder@example.com',
    crypt('Letmerelax', gen_salt('bf', 12))
);

-- Seed project
INSERT INTO projects (id, name, description, owner_id) VALUES (
    'b0000000-0000-0000-0000-000000000001',
    'TaskFlow Demo Project',
    'A sample project to demonstrate the TaskFlow API',
    'a0000000-0000-0000-0000-000000000001'
);

-- Seed tasks (todo, in_progress, done) — all created by seed user
INSERT INTO tasks (id, title, description, status, priority, project_id, creator_id) VALUES
    ('c0000000-0000-0000-0000-000000000001', 'Design database schema',   'ERD and migration files',   'done',        'high',   'b0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001'),
    ('c0000000-0000-0000-0000-000000000002', 'Implement REST API',        'Controllers and services',  'in_progress', 'high',   'b0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001'),
    ('c0000000-0000-0000-0000-000000000003', 'Write integration tests',   'Cover auth + task flows',   'todo',        'medium', 'b0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001');
