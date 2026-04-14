-- V1__create_schema.sql
-- Full schema: users, projects, tasks (with creator_id), trigger, indexes.
-- Status/priority stored as VARCHAR + CHECK constraints (avoids JPA↔PostgreSQL enum friction).

-- =============================================
-- 1. Tables
-- =============================================

CREATE TABLE users (
    id         UUID                     PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(255)             NOT NULL,
    email      VARCHAR(255)             NOT NULL UNIQUE,
    password   VARCHAR(255)             NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE projects (
    id          UUID                     PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(255)             NOT NULL,
    description TEXT,
    owner_id    UUID                     NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_project_owner FOREIGN KEY (owner_id)
        REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE tasks (
    id          UUID                     PRIMARY KEY DEFAULT gen_random_uuid(),
    title       VARCHAR(255)             NOT NULL,
    description TEXT,
    status      VARCHAR(20)              NOT NULL DEFAULT 'todo'
                    CHECK (status IN ('todo', 'in_progress', 'done')),
    priority    VARCHAR(20)              NOT NULL DEFAULT 'medium'
                    CHECK (priority IN ('low', 'medium', 'high')),
    project_id  UUID                     NOT NULL,
    assignee_id UUID,
    creator_id  UUID                     NOT NULL,
    due_date    DATE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_task_project  FOREIGN KEY (project_id)
        REFERENCES projects(id) ON DELETE CASCADE,
    CONSTRAINT fk_task_assignee FOREIGN KEY (assignee_id)
        REFERENCES users(id)    ON DELETE SET NULL,
    CONSTRAINT fk_task_creator  FOREIGN KEY (creator_id)
        REFERENCES users(id)    ON DELETE RESTRICT
);



-- =============================================
-- 3. Performance Indexes
-- =============================================

CREATE INDEX idx_users_email            ON users(email);
CREATE INDEX idx_projects_owner_id      ON projects(owner_id);
CREATE INDEX idx_tasks_project_id       ON tasks(project_id);
CREATE INDEX idx_tasks_status           ON tasks(status);
CREATE INDEX idx_tasks_assignee_id      ON tasks(assignee_id);
CREATE INDEX idx_tasks_creator_id       ON tasks(creator_id);
CREATE INDEX idx_tasks_project_status   ON tasks(project_id, status);
CREATE INDEX idx_tasks_project_assignee ON tasks(project_id, assignee_id);
