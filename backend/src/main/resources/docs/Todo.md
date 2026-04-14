# TaskFlow — TODO & Future Enhancements

This file tracks intentional shortcuts and planned future improvements.
Items here are **out of scope for the current implementation** but are documented
to demonstrate awareness of the tradeoffs.

---

## Future Scope / Enhancements

### Rate Limiting

- [ ] **Per-IP Rate Limiting** — Currently rate limiting is applied globally (100 req/min
  shared across all clients). A future enhancement would key the limit by originating IP
  address using a `ConcurrentHashMap<String, TokenBucket>` or delegate to a Redis-backed
  solution (e.g., Bucket4j + Redisson) for distributed deployments.
- [ ] **Per-User Rate Limiting** — Apply differentiated limits per authenticated user identity
  (keyed by `userId` post JWT validation), allowing stricter limits for anonymous traffic
  and more generous limits for authenticated users.
- [ ] **Standard Rate-Limit Response Headers** — Return `X-RateLimit-Limit`,
  `X-RateLimit-Remaining`, and `Retry-After` headers on `429` responses per RFC 6585.

---

### Authentication

- [ ] **Refresh Tokens** — Replace the current 24-hour access token with short-lived access
  tokens (15 min) + long-lived refresh tokens stored server-side, reducing the blast radius
  of a leaked token.
- [ ] **Token Revocation / Logout** — Add a Redis-backed token blacklist to allow
  immediately invalidating a JWT before its natural expiry (i.e., a proper logout flow).
- [ ] **Password Reset Flow** — Email-based password reset via time-limited signed links.

---

### API Documentation

- [ ] **Swagger / OpenAPI UI** — Add `springdoc-openapi` and expose `/v3/api-docs` +
  `/swagger-ui.html` endpoints. When added, also include them in the `AuthFilter` bypass list.
- [x] **Exception Handling Standardization** — *Implemented*. `AppException` refactored to specific
  subclasses (`ResourceNotFoundException`, `BadRequestException`, `UnauthorizedException`, etc.).
  Replaced 404 statuses for missing relational data (e.g. project ID in task creation) with 400 Bad Request.
  Standardized all error responses to map to `ApiErrorResponse` model with `error` and optional `fields`.
  Also restricted due date creation/update progressively inside the service layer to prevent assigning tasks to dates strictly in the past and hid the raw traceback of internal server errors mappings for data leakage safety.
  Removed unnecessary database triggers for timestamp management mapped through Hibernate's `@UpdateTimestamp` mapping directly in application queries.

### Deployment & Configuration Security

- [x] **Runtime Environment Propagation** — Adopted the Twelve-Factor App methodology by injecting sensitive deployment secrets (e.g., `JWT_SECRET`, Database credentials) strictly via a `.env` file instead of baking them fundamentally within the Docker Image history via `ENV`.
  > **Note regarding Docker BuildKit Secrets**: BuildKit secrets (`--mount=type=secret`) are inherently strictly available only during *build time* (like fetching private artifact tokens). Runtime frameworks like Spring Boot require their contextual configuration constants active during *startup-time* when the container boots. Therefore, securing sensitive parameters fundamentally shifts away from the Dockerfile into container orchestration (`docker-compose` scaling `.env` locally, or Kubernetes Secrets in production).

---

### Observability

- [ ] **Distributed Tracing** — Integrate OpenTelemetry agent for trace propagation and
  correlation IDs across service calls.
- [ ] **Prometheus Metrics** — Expose Micrometer metrics via `/actuator/prometheus` for
  scraping in a Grafana/Prometheus stack.
- [ ] **Structured Request Logging** — Log each request/response with duration, status code,
  and `userId` using a dedicated logging filter.

---

### Scalability

- [ ] **Distributed Rate Limiting** — Replace the in-memory `AtomicInteger` window with a
  Redis-backed Bucket4j store so rate limits are enforced correctly across multiple
  application instances (horizontal scaling).
- [ ] **HikariCP Tuning** — Profile and tune connection pool settings (`maximumPoolSize`,
  `connectionTimeout`, `idleTimeout`) based on realistic load test results.
- [ ] **Project Membership Mapping Table** — The current `GET /projects` query uses a
  correlated `EXISTS` subquery that scans all projects globally to find ones where the
  user is an assignee (O(all projects) evaluated by the planner, even with the composite
  index on `tasks(project_id, assignee_id)`). At scale (millions of projects), a dedicated
  `project_members(project_id, user_id, role)` table with an index on `user_id` would turn
  this into a single O(memberships) index scan. It also decouples membership from task
  assignment: currently, if the owner removes the last task assigned to a user, that user
  silently loses access to the project — a membership table makes access an explicit,
  persistent fact.
  > **Note on historical context:** When a user is unassigned from a task, consider whether
  > they should retain **view-only** access to it. Previous task history (description, status
  > transitions) can serve as institutional memory / reference for future work. A
  > `project_members` `role` column (e.g. `viewer`, `member`, `owner`) makes this trivial:
  > set role to `viewer` instead of removing the row on unassignment.
- [ ] **Circuit Breaker and Time Limiter** — The async worker pool currently has no protection
  against a degraded or unresponsive database. A slow query blocks a worker thread for its
  full duration; enough concurrent slow queries exhaust the pool and the service stops
  accepting requests. A circuit breaker wraps the repository layer: after N consecutive
  failures it opens the circuit and fails fast with a `503` rather than queuing indefinitely.
  A time limiter caps the maximum wall-clock time any single operation may take, converting
  a hung query into a defined timeout error. Both patterns keep the application responsive
  under partial infrastructure failure and are standard practice for any service with an
  external dependency.

---

### Features

- [ ] **Collaborative Task Creation** — Currently only the project owner can create tasks.
  Future enhancement: allow any project member (e.g. an assignee) to create new tasks,
  with configurable per-project permissions.
- [ ] **Cursor-based Pagination** — Add cursor-based pagination to `GET /projects` and
  `GET /projects/:id/tasks` (currently returns all records).
- [x] **Cross-Project Task View (`GET /tasks`)** — **Implemented.** `GET /tasks` returns
  all tasks assigned to the authenticated user across all their projects. Supports an
  optional `?status=` filter. Backed by a single index scan on `idx_tasks_assignee_id`.
- [ ] **View-Only Access for Unassigned Users** — When a user is removed from a task (or
  their last task in a project is deleted), they currently lose all access to the project.
  Future enhancement: retain **read-only** access so that previously assigned users can
  still reference past task details (description, status history) as institutional memory.
  Requires the `project_members` table (see Scalability) with a `role` column — on
  unassignment, set `role = 'viewer'` instead of removing the row.
- [ ] **Task Position / Ordering** — Add a `position` field to `TaskEntity` to support
  drag-and-drop reordering within a project column.
- [ ] **Real-time Updates** — WebSocket or SSE endpoint for live task status change
  notifications to connected clients (requires backend + frontend support).
- [ ] **Dark Mode (Frontend)** — Persisted dark mode toggle via `localStorage`.
- [ ] **Email Notifications** — Notify assignees via email when a task is assigned or
  its due date is approaching.
- [ ] **Event-Driven Architecture for High-Scale Assignment and Completion** — At high
  throughput, every task state change (assignment, status transition to `done`) triggers
  multiple downstream concerns synchronously: sending notifications, writing audit records,
  updating analytics. Coupling all of that to the HTTP request lifecycle increases latency
  and creates a single point of failure. The correct decoupling is to publish an event to a
  Kafka topic on each state change and let independent consumers handle each concern at
  their own pace. The API becomes a thin producer; a notification consumer, an audit
  consumer, and an analytics consumer each subscribe to the same topic and process events
  independently. This also enables replay — if the notification service is down during a
  burst, it catches up from the Kafka offset without data loss.
- [ ] **Explicit Project Permission Grants** — Currently project visibility is derived from
  task involvement: a user can list a project only if they own it or are assigned to at
  least one task in it. This means access is implicit and volatile — removing a user from
  their last task silently revokes their project access. Once the `project_members` table
  is in place, project owners should be able to explicitly grant access to specific users
  independent of task assignment. This enables invited stakeholders, auditors, or managers
  to view a project without needing a task assigned to them, and makes access an explicit,
  persistent, auditable fact rather than a side effect of task state.
