package com.ms.task.management.repository;

import com.ms.task.management.entity.ProjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ProjectRepository extends JpaRepository<ProjectEntity, UUID> {

    /**
     * Returns all projects the user owns OR is assigned to at least one task in.
     *
     * Uses UNION instead of OR/EXISTS — the planner executes two efficient index scans
     * (one on projects.owner_id, one on tasks.assignee_id + join to projects) and
     * deduplicates via UNION (implicit DISTINCT). Avoids the correlated subquery pattern.
     *
     * Indexes used:
     *   - idx_projects_owner_id        → first branch
     *   - idx_tasks_project_assignee   → second branch (composite: project_id, assignee_id)
     */
    @Query(value = """
            SELECT p.* FROM projects p WHERE p.owner_id = :userId
            UNION
            SELECT p.* FROM projects p
              INNER JOIN tasks t ON t.project_id = p.id
            WHERE t.assignee_id = :userId
            """,
           nativeQuery = true)
    List<ProjectEntity> findProjectsAccessibleToUser(@Param("userId") UUID userId);

    /**
     * Checks if a project exists and is owned by the given user. Uses EXISTS for
     * short-circuit evaluation — stops on first matching row.
     */
    @Query(value = "SELECT EXISTS(SELECT 1 FROM projects WHERE id = :id AND owner_id = :ownerId)",
           nativeQuery = true)
    boolean existsByIdAndOwnerId(@Param("id") UUID id, @Param("ownerId") UUID ownerId);
}
