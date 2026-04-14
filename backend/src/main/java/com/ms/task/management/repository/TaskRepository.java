package com.ms.task.management.repository;

import com.ms.task.management.entity.TaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TaskRepository extends JpaRepository<TaskEntity, UUID> {

    // ── Project-scoped task listing (single query for all filter combinations) ────

    /**
     * Lists tasks in a project with optional status and assignee filters.
     *
     * Nullable parameter pattern:
     *   (:status IS NULL OR t.status = :status)   → filter ignored when null
     *   (:assigneeId IS NULL OR ...)              → filter ignored when null
     *
     * CAST(:x AS ...) is required because PostgreSQL JDBC can't infer the type
     * of a null parameter without an explicit cast.
     *
     * Index used: idx_tasks_project_id (always), idx_tasks_project_status or
     * idx_tasks_project_assignee when filters are non-null.
     *
     * ORDER BY created_at DESC gives newest-first, a sensible default.
     */
    @Query(value = """
            SELECT * FROM tasks t
            WHERE t.project_id = :projectId
              AND (CAST(:status AS VARCHAR) IS NULL OR t.status = :status)
              AND (CAST(:assigneeId AS UUID) IS NULL OR t.assignee_id = :assigneeId)
            ORDER BY t.created_at DESC
            """,
           nativeQuery = true)
    List<TaskEntity> findByProjectFilters(
            @Param("projectId") UUID projectId,
            @Param("status") String status,
            @Param("assigneeId") UUID assigneeId);

    // ── Cross-project: my tasks ──────────────────────────────────────────────

    /**
     * Lists all tasks assigned to a user across all projects, with optional status filter.
     *
     * Index used: idx_tasks_assignee_id.
     * ORDER BY due_date ASC NULLS LAST puts urgent tasks first, unscheduled at the end.
     */
    @Query(value = """
            SELECT * FROM tasks t
            WHERE t.assignee_id = :assigneeId
              AND (CAST(:status AS VARCHAR) IS NULL OR t.status = :status)
            ORDER BY t.due_date ASC NULLS LAST, t.created_at DESC
            """,
           nativeQuery = true)
    List<TaskEntity> findMyTasks(
            @Param("assigneeId") UUID assigneeId,
            @Param("status") String status);

    // ── Existence check ─────────────────────────────────────────────────────

    /**
     * Checks if the user has at least one task assigned in the given project.
     * Used for access control (owner OR assignee). EXISTS short-circuits on first row.
     *
     * Index used: idx_tasks_project_assignee (composite).
     */
    @Query(value = "SELECT EXISTS(SELECT 1 FROM tasks WHERE project_id = :projectId AND assignee_id = :assigneeId)",
           nativeQuery = true)
    boolean existsByProjectIdAndAssigneeId(
            @Param("projectId") UUID projectId,
            @Param("assigneeId") UUID assigneeId);

    /**
     * Checks if the user has created at least one task in the given project.
     * Used as the third access grant for project task listing: owner OR assignee OR creator.
     * Rationale: task creators have a legitimate interest in seeing the tasks they started,
     * even if they are not the project owner or currently assigned to any task.
     *
     * Index used: idx_tasks_creator_id.
     */
    @Query(value = "SELECT EXISTS(SELECT 1 FROM tasks WHERE project_id = :projectId AND creator_id = :creatorId)",
           nativeQuery = true)
    boolean existsByProjectIdAndCreatorId(
            @Param("projectId") UUID projectId,
            @Param("creatorId") UUID creatorId);

    // ── Stats aggregation ───────────────────────────────────────────────────

    /**
     * Returns [status (VARCHAR), count (BIGINT)] grouped by status.
     *
     * Index used: idx_tasks_project_status (composite covers both WHERE and GROUP BY).
     */
    @Query(value = """
            SELECT t.status, COUNT(*) AS cnt
            FROM tasks t
            WHERE t.project_id = :projectId
            GROUP BY t.status
            """,
           nativeQuery = true)
    List<Object[]> getStatusCountsByProjectId(@Param("projectId") UUID projectId);

    /**
     * Returns [assignee_id (UUID, nullable), count (BIGINT)] grouped by assignee.
     * Unassigned tasks appear with assignee_id = null.
     *
     * Index used: idx_tasks_project_assignee (composite covers both WHERE and GROUP BY).
     */
    @Query(value = """
            SELECT t.assignee_id, COUNT(*) AS cnt
            FROM tasks t
            WHERE t.project_id = :projectId
            GROUP BY t.assignee_id
            """,
           nativeQuery = true)
    List<Object[]> getAssigneeCountsByProjectId(@Param("projectId") UUID projectId);
}
