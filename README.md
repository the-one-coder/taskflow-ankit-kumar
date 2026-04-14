# TaskFlow — Task Management API

A production-oriented REST API for task and project management. Built with Java 17 and Spring Boot, backed by PostgreSQL, and containerised with Docker.

This is a backend-only submission. The problem statement asks for Go — Java was used instead, as noted. A full OpenAPI 3.0 specification is provided at `src/main/resources/docs/openapi.yaml` in place of a frontend.

---

## 1. Overview

TaskFlow lets users register, create projects, and manage tasks across teams. The primary flows are:

- Register or log in and receive a JWT
- Create projects and author tasks within them
- Assign tasks to users, filter by status or assignee
- View aggregate task statistics per project

**Tech stack**

| Layer | Technology |
|---|---|
| Runtime | Java 17 |
| Web framework | Spring Boot 4 |
| Database | PostgreSQL 15 |
| Schema migrations | Flyway |
| Auth | Stateless JWT (HS256, 24-hour expiry) |
| Password hashing | BCrypt, cost 12 |
| Containerisation | Docker + Docker Compose |
| Build tool | Gradle (wrapper included — no local install needed) |

---

## Documentation

Three companion documents are kept alongside this codebase:

| Document | Location | Purpose |
|---|---|---|
| **OpenAPI Specification** | `backend/src/main/resources/docs/openapi.yaml` | Complete API contract in OpenAPI 3.0 format. Covers every endpoint, request/response schema, auth requirements, error codes, and field-level permission notes. Use this to understand the full API surface or to import into Postman / Insomnia directly if you prefer not to use the included collection. |
| **Postman Collection** | `postman/TaskFlow_API.postman_collection.json` | A ready-to-run request collection covering the full happy-path and error-path scenarios across auth, projects, and tasks. Requests are ordered to build state progressively. Auto-captures tokens and IDs into collection variables so you do not need to copy anything manually between requests. |
| **Todo & Future Scope** | `backend/src/main/resources/docs/Todo.md` | Tracks every intentional shortcut taken and every planned enhancement. Organised by concern: rate limiting, auth, observability, scalability, and features. Distinguishes implemented items from open work. Intended to show that tradeoffs were made consciously rather than overlooked. |

---


## 2. Architecture Decisions

### Layered architecture with strict boundary enforcement

The application is split into three layers: controllers handle HTTP concerns, services contain business logic, and repositories handle data access. Entities never cross the service boundary outward — dedicated mappers convert to response objects before anything is serialised. This keeps the HTTP contract decoupled from the database schema.

### Custom authentication middleware, no framework magic

Rather than delegating to a framework's built-in security module, authentication is handled by two HTTP middleware components chained in a fixed order:

1. **Rate limiter** — runs first, before any token parsing or database access. Uses a fixed-window counter with a compare-and-set reset to handle concurrent requests at window boundaries without race conditions. Rejects excess requests with `429` immediately.
2. **Auth middleware** — validates the `Authorization: Bearer <token>` header and parses the JWT. On success, it writes the caller's identity (`userId`, `email`) into a request-scoped context that downstream handlers read via a static accessor. On failure, it short-circuits with `401`.

Both components are registered explicitly rather than through component scanning. This matters because auto-scanning and explicit registration both active at once is a common gotcha that causes middleware to run twice — breaking the bypass list for public paths (`/auth/register`, `/auth/login`) and causing every login request to fail authentication before it reaches the handler.

### Async request handling with context propagation

Request processing is offloaded from the I/O thread to a configurable worker pool. The tricky part is that request-scoped context (identity, correlation IDs) lives on the thread that received the request, not the thread that processes it. A decorator in the async configuration captures that context before handoff and restores it on the worker thread, so identity lookups work transparently regardless of which thread is running.

### All queries are explicit SQL

Every database query is written as plain SQL. There is no query generation, no lazy loading, and no ORM-constructed joins. Nullable filter parameters follow a pattern that collapses all filter combinations into a single query, letting the database engine choose the right index path regardless of which filters are active.

### Access control model

| Operation | Who is permitted |
|---|---|
| Create task | Project owner only |
| Update task — any field | Project owner or task creator |
| Update task — status only | Task assignee (cannot change title, description, priority, assignee, or due date) |
| Delete task | Project owner or task creator |
| View project tasks or stats | Project owner, any assignee in the project, any task creator in the project |
| Update or delete project | Project owner only |

The access model for reading tasks follows a need-to-know principle. Tasks frequently carry sensitive context — assignee identities, descriptions, deadlines. Exposing all of that to any authenticated user in the system is a data privacy risk and widens the blast radius of any compromised account. Only personnel directly involved in a project can see its tasks.

The ordering of access checks is also deliberate: resource existence is always verified before authorization is evaluated. Returning `403` for a resource that doesn't exist leaks whether it exists. The correct sequence is `404` first, then `403` if the resource is found but the caller lacks access.

### Error contract

All errors use the same response shape:

```json
{ "error": "description of what went wrong" }
```

Validation failures include per-field detail:

```json
{ "error": "validation failed", "fields": { "title": "must not be empty if provided" } }
```

HTTP status codes follow standard conventions. One distinction worth calling out: `404` is reserved for resources that do not exist. A request that references a valid-looking ID that corresponds to nothing (e.g. a task update for an unknown task ID) gets `404`. A request that is structurally malformed relative to current state — such as creating a task in a project that no longer exists — gets `400`, because the problem is with the request, not with the route.

Unhandled errors return `500` with the message `"internal server error"`. The actual cause is logged server-side and never surfaced to clients.

### Configuration externalisation

Every configurable value — connection strings, JWT secret, thread pool sizes, rate limit thresholds — lives in `application.yml` and is populated from environment variables at startup. There are no hardcoded defaults in application code. If a required variable is absent the application fails immediately on startup with a clear binding error rather than running in a broken state.

### What was deliberately left out

- **Frontend** — backend-only submission. OpenAPI spec provided instead.
- **Framework-managed security** — the manual middleware approach makes the request lifecycle explicit and avoids fighting with framework auto-configuration for this scope.
- **Distributed rate limiting** — the in-memory window is correct for a single instance. Moving to a Redis-backed sliding window with atomic Lua scripts is the right path for horizontally scaled deployments, and is tracked in `docs/Todo.md`.
- **Project membership table** — project access is currently resolved by querying task involvement directly. A dedicated membership table with a role column (`owner`, `manager`, `member`) is the correct design for scale and for supporting delegated permissions, but is out of scope here.
- **Token revocation** — JWTs are stateless. A proper logout endpoint requires a short-lived Redis blacklist keyed on the token's unique ID.
- **Down migrations** — the schema is stable and migration rollback scripts were not included. This would be a hard requirement before any production deployment.

---

## 3. Running Locally

You need Docker and Docker Compose. Nothing else.

```bash
git clone <repo-url>
cd taskflow-ankit

# Copy and configure environment variables
# Edit JWT_SECRET to a random 32+ character string before sharing with anyone
cp .env.example .env

# Build and start everything: PostgreSQL → migrations → API
docker compose up --build
```

The API is available at `http://localhost:8080/api/v1`.

**Without Docker** (requires a local PostgreSQL instance):

Create a `.env.local` file inside the `backend/` directory with `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` set to your local values, then:

```bash
cd backend
./gradlew bootRun
```

The build script picks up `.env.local` automatically and injects the variables into the process environment.

---

## 4. Migrations

Migrations run automatically as part of `docker compose up`. A dedicated `migrate` container runs Flyway against PostgreSQL before the API starts. The API container has an explicit dependency on the migration container completing successfully — if migrations fail, the API does not start.

Flyway is disabled in the application configuration. Schema management is entirely the responsibility of the compose service.

Migration files are at `backend/src/main/resources/db/migration`:

| Version | Description |
|---|---|
| `V1__create_schema.sql` | Creates `users`, `projects`, and `tasks` tables with foreign key constraints and performance indexes |
| `V2__seed_data.sql` | Seeds one user, one project, and three tasks at different statuses |

---

## 5. Test Credentials

The seed migration creates the following account:

```
Email:    thepoorcoder@example.com
Password: Letmerelax
```

The seed project is `TaskFlow Demo Project` with three tasks: one `done`, one `in_progress`, one `todo`.

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"thepoorcoder@example.com","password":"Letmerelax"}' | jq -r .token)
```

---

## 6. API Reference

Base URL: `http://localhost:8080/api/v1`

A full OpenAPI 3.0 specification is at `src/main/resources/docs/openapi.yaml`.

### Global Headers

All API endpoints (except `/actuator/**`) require the following header for request tracing:
```
X-Correlation-ID: <valid-uuid-string>
```
If this header is missing or malformed, the API will reject the request with `400 Bad Request`. This UUID is injected into the MDC and included in all server logs to trace flows end-to-end. 

*(Note: The provided Postman collection currently uses a constant test UUID `123e4567-e89b-12d3-a456-426614174000` for all requests to simplify testing).*

### Authentication

All endpoints except `/auth/register` and `/auth/login` additionally require:
```
Authorization: Bearer <token>
```

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| POST | `/auth/register` | None | Register. Returns JWT and user object. Responds `409` if email is taken. |
| POST | `/auth/login` | None | Login. Returns JWT and user object. |

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"name":"Jane Doe","email":"jane@example.com","password":"secret1234"}'
```
```json
{
  "token": "<jwt>",
  "user": { "id": "uuid", "name": "Jane Doe", "email": "jane@example.com" }
}
```

### Projects

| Method | Endpoint | Description |
|---|---|---|
| GET | `/projects` | List projects the caller owns or is involved in |
| POST | `/projects` | Create a project — caller becomes owner |
| GET | `/projects/:id` | Project details including all its tasks |
| PATCH | `/projects/:id` | Update name and/or description (owner only) |
| DELETE | `/projects/:id` | Delete project and all its tasks (owner only) |

### Tasks

| Method | Endpoint | Description |
|---|---|---|
| GET | `/projects/:id/tasks` | List tasks. Supports `?status=todo\|in_progress\|done` and `?assignee=<uuid>` |
| POST | `/projects/:id/tasks` | Create a task (project owner only) |
| PATCH | `/tasks/:id` | Update task fields (role-dependent — see §2) |
| DELETE | `/tasks/:id` | Delete task (project owner or task creator) |
| GET | `/tasks` | All tasks assigned to the caller across all projects |

```bash
# Create a task
curl -s -X POST http://localhost:8080/api/v1/projects/$PROJECT_ID/tasks \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"title":"Write integration tests","priority":"high","due_date":"2026-05-01"}'

# Assignee updating their status
curl -s -X PATCH http://localhost:8080/api/v1/tasks/$TASK_ID \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"status":"in_progress"}'
```

**Due date validation:** setting a due date in the past returns `400`. This is enforced in the service layer, not by a database constraint.

### Stats (bonus endpoint)

```
GET /projects/:id/stats
```
```json
{
  "by_status": { "todo": 1, "in_progress": 1, "done": 1 },
  "by_assignee": [
    { "assignee_id": null, "count": 2 },
    { "assignee_id": "uuid", "count": 1 }
  ]
}
```

### Error reference

| Status | Meaning |
|---|---|
| 400 | Malformed request, failed validation, or invalid reference to another resource |
| 401 | Missing or invalid token |
| 403 | Authenticated but not permitted |
| 404 | Resource does not exist |
| 409 | Conflict — e.g. email already registered |
| 429 | Rate limit exceeded |
| 500 | Unexpected server error — details logged, not exposed |

---

## 7. Environment Variables

Loaded from `docker/.env` when running via Compose, or `.env.local` for local development.

| Variable | Description |
|---|---|
| `POSTGRES_DB` | Database name |
| `POSTGRES_USER` | Database user |
| `POSTGRES_PASSWORD` | Database password |
| `DB_URL` | Full JDBC connection string for the API (`jdbc:postgresql://db:5432/<db>`) |
| `DB_USERNAME` | API database user |
| `DB_PASSWORD` | API database password |
| `JWT_SECRET` | Signing secret for JWTs — **minimum 32 characters** |

Credentials are never baked into the Docker image. The `Dockerfile` contains no `ENV` directives for secrets. Everything is injected at container startup through Compose's `env_file`. This keeps the image identical across environments — dev, staging, and production run the same artifact with different configuration.

---

## 8. What I'd Do With More Time

**Project membership table** — the current approach determines project access by checking task involvement, which works but does not scale cleanly to more nuanced roles. A `project_members` table with an explicit role column would make permissions declarative, enable a Manager role with delegated task creation, and remove the need to query tasks at all for access decisions.

**View-only access for former participants** — once a membership table exists, users who were previously assigned to tasks but have since been reassigned could retain read-only access to project history. Currently, unassigning someone removes their access immediately.

**Token revocation** — there is no logout endpoint. Any valid token remains usable until expiry. A short-lived Redis store keyed by the token's unique claim would allow immediate invalidation.

**Distributed rate limiting** — the current window is local to one process. For a multi-instance deployment the limiter needs to be backed by a shared store — Redis with Lua scripts for atomicity is the standard approach.

**Cursor-based pagination** — list endpoints currently return all matching records. Page parameters are documented in the OpenAPI spec but not implemented. For large datasets, cursor-based pagination is more appropriate than page-offset.

**Down migrations** — rollback scripts were not written. This is acceptable for early development but would be required for any production deployment where schema changes may need to be undone safely.

**Integration tests** — the service compiles and behaves correctly, but there is no automated test coverage. At minimum, the auth flow and the task lifecycle (create → assign → status update → delete) should be covered against a real database.

**Request audit logging** — the request context already carries `userId` and the correlation data needed for tracing. A logging middleware that records method, path, status, duration, and caller identity per request would give a complete audit trail at zero additional infrastructure cost.

**Circuit breaker and time limiter** — the async worker pool has no protection against a slow or unresponsive database. A long-running query holds a worker thread until it completes or the connection times out; enough of them in parallel exhaust the pool and the service stops accepting new requests entirely. A circuit breaker addresses this by tracking consecutive failures and, once a threshold is crossed, opening the circuit and rejecting calls immediately with `503` rather than letting them queue. A time limiter enforces a hard wall-clock cap per operation, converting a hung query into a predictable timeout error. Together they bound the worst-case impact of database degradation to a window of failures rather than a full service outage.

**Event-driven processing for high-scale task events** — today, every task assignment or completion triggers downstream concerns — notifications, audit records, analytics — synchronously within the same request. At meaningful scale that coupling becomes a problem: a slow notification service slows down every task update, and a transient failure in any downstream step causes the whole operation to fail. The right approach is to decouple these concerns by publishing a lightweight event to a Kafka topic on each significant state change (task assigned, task completed) and letting independent consumers process each concern at their own pace and on their own retry schedule. If the notification consumer is down during a traffic spike, it simply catches up from its Kafka offset when it recovers — no data loss, no backpressure on the API.

**Explicit project permission grants** — project visibility is currently implicit and derived from task involvement: a user sees a project only if they own it or are assigned to at least one task in it. This means access can disappear silently when the last task assigned to a user is deleted or reassigned. Once the `project_members` table exists, the natural next step is to let project owners explicitly grant access to specific individuals — stakeholders, auditors, or managers — regardless of whether those people have a task assigned. This makes access a deliberate, auditable decision rather than a side effect of task state.

**Shortcuts taken**

This submission was built with the assistance of Antigravity, an AI coding tool (free tier). The free tier imposes context window limits, which meant some decisions were made without full visibility of changes made earlier in the session. In practice this led to occasional drift between internal docs (particularly `implementation_details.md`) and the actual code — for example, the implementation doc still references `AppException` and `application.properties` which have since been refactored. The architecture decisions and access control model are my own; the AI was used primarily to accelerate boilerplate generation and to maintain consistency across a large set of files. I reviewed and corrected the output throughout.
