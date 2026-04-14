package com.ms.task.management.service.impl;

import com.ms.task.management.dto.request.CreateTaskRequest;
import com.ms.task.management.dto.request.UpdateTaskRequest;
import com.ms.task.management.dto.response.ProjectStatsResponse;
import com.ms.task.management.dto.response.TaskListResponse;
import com.ms.task.management.dto.response.TaskResponse;
import com.ms.task.management.entity.ProjectEntity;
import com.ms.task.management.entity.TaskEntity;
import com.ms.task.management.entity.TaskStatus;
import com.ms.task.management.exception.BadRequestException;
import com.ms.task.management.exception.ForbiddenException;
import com.ms.task.management.exception.ResourceNotFoundException;
import com.ms.task.management.mapper.TaskMapper;
import com.ms.task.management.repository.ProjectRepository;
import com.ms.task.management.repository.TaskRepository;
import com.ms.task.management.service.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {

    private final TaskRepository    taskRepository;
    private final ProjectRepository projectRepository;
    private final TaskMapper        taskMapper;

    // ── Create ───────────────────────────────────────────────────────────────

    /**
     * Creates a task in a project.
     *
     * Authorization: only the project owner can create tasks. This keeps task
     * management authority clear — the owner controls what work exists in their project.
     *
     * Future scope: a "Project Manager" role could be introduced as an intermediate
     * permission tier between owner and assignee, with the ability to create and
     * assign tasks without owning the project. This would require a project_members
     * junction table and a role column.
     */
    @Override
    @Transactional
    public TaskResponse create(UUID projectId, UUID creatorId, CreateTaskRequest req) {
        // 1. Project must exist
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("project not found"));

        // 2. Only the project owner can create tasks (see Javadoc above for future scope)
        if (!project.getOwnerId().equals(creatorId)) {
            throw new ForbiddenException(
                    "forbidden: only the project owner can create tasks. " +
                    "Future scope: a Project Manager role will allow delegated task creation.");
        }

        // 3. Validate due date — must not be in the past
        if (req.getDueDate() != null && req.getDueDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("due date must not be in the past");
        }

        // 4. Map and persist (status=TODO, priority defaults to MEDIUM if null)
        TaskEntity saved = taskRepository.saveAndFlush(taskMapper.toEntity(req, projectId, creatorId));
        log.info("Task created successfully. TaskId: {} in ProjectId: {} by CreatorId: {}", saved.getId(), projectId, creatorId);
        return taskMapper.toResponse(saved);
    }

    // ── List (project-scoped) ────────────────────────────────────────────────

    /**
     * Lists tasks in a project, with optional status and assignee filters.
     *
     * Authorization model (need-to-know principle):
     *   1. Project owner     — full visibility: they manage the project.
     *   2. Task assignee     — sees tasks because they are responsible for them.
     *   3. Task creator      — sees tasks because they initiated them and may need to
     *                          follow up (e.g., after being re-assigned away).
     *
     * Security rationale: exposing task details (title, description, assignees, due dates)
     * to arbitrary authenticated users is a data-privacy risk. Tasks may contain sensitive
     * business context. Only personnel directly involved with a project should have
     * visibility — keeping the blast radius of a compromised account small.
     *
     * Future scope: an explicit Admin role would bypass this check for audit purposes.
     */
    @Override
    @Transactional(readOnly = true)
    public TaskListResponse listByProject(UUID userId, UUID projectId, TaskStatus status, UUID assigneeId) {
        // 1. Project must exist — 404 before any auth check
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("project not found"));

        // 2. Enforce need-to-know access: owner OR assignee OR creator
        if (!isProjectParticipant(userId, project, projectId)) {
            throw new ForbiddenException(
                    "forbidden: only the project owner, task assignees, or task creators " +
                    "can view tasks in this project");
        }

        // 3. Single native query handles all filter combinations via nullable params
        String statusValue = (status != null) ? status.getValue() : null;
        log.debug("Listing tasks for ProjectId: {} by UserId: {} (status filter: {}, assignee filter: {})", projectId, userId, statusValue, assigneeId);
        List<TaskEntity> tasks = taskRepository.findByProjectFilters(projectId, statusValue, assigneeId);

        log.debug("Found {} tasks in ProjectId: {}", tasks.size(), projectId);
        return new TaskListResponse(
                tasks.stream().map(taskMapper::toResponse).collect(Collectors.toList()));
    }

    // ── List (cross-project: my tasks) ───────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public TaskListResponse listMyTasks(UUID userId, TaskStatus status) {
        // Single native query — nullable status pattern handles with/without filter.
        String statusValue = (status != null) ? status.getValue() : null;
        log.debug("Fetching cross-project my-tasks for UserId: {} (status filter: {})", userId, status);
        List<TaskEntity> tasks = taskRepository.findMyTasks(userId, statusValue);

        log.debug("Found {} my-tasks for UserId: {}", tasks.size(), userId);
        return new TaskListResponse(
                tasks.stream().map(taskMapper::toResponse).collect(Collectors.toList()));
    }

    // ── Update ───────────────────────────────────────────────────────────────

    /**
     * Updates a task with granular, role-aware field permissions.
     *
     * Authorization and field-level permission matrix:
     *
     * | Who              | Allowed Fields                                            |
     * |------------------|-----------------------------------------------------------|
     * | Project owner    | All fields: title, description, status, priority,         |
     * |                  | assignee_id, due_date                                     |
     * | Task creator     | All fields (same as owner — they authored the task)        |
     * | Task assignee    | status only. Cannot change title, description, priority,   |
     * |                  | assignee_id, or due_date — those are scheduling/definition |
     * |                  | decisions that belong to the owner/creator.                |
     * | Anyone else      | 403 Forbidden                                             |
     *
     * Rationale: assignees need to update their work state (status) to reflect progress.
     * Decisions about priority, scope, or deadlines belong to the project owner or
     * task creator.
     */
    @Override
    @Transactional
    public TaskResponse update(UUID userId, UUID taskId, UpdateTaskRequest req) {
        // 1. Fetch task — 404 if not found
        TaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("task not found"));

        // 2. Fetch parent project (FK guarantees it exists, use BadRequest for safety)
        ProjectEntity project = projectRepository.findById(task.getProjectId())
                .orElseThrow(() -> new BadRequestException("associated project not found"));

        // 3. Determine the caller's role
        boolean isOwner    = project.getOwnerId().equals(userId);
        boolean isCreator  = task.getCreatorId().equals(userId);
        boolean isAssignee = task.getAssigneeId() != null && task.getAssigneeId().equals(userId);

        // 4. Reject if no role at all
        if (!isOwner && !isCreator && !isAssignee) {
            throw new ForbiddenException(
                    "forbidden: only the project owner, task creator, or task assignee can update a task");
        }

        // 5. Due date validation (applies to all roles that can set it)
        if (req.getDueDate() != null && req.getDueDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("due date must not be in the past");
        }

        // 6. Assignees (not owner, not creator) have restricted write access
        if (!isOwner && !isCreator && isAssignee) {
            boolean attemptingRestrictedField =
                    req.getTitle()       != null ||
                    req.getDescription() != null ||
                    req.getPriority()    != null ||
                    req.getAssigneeId()  != null ||
                    req.getDueDate()     != null;

            if (attemptingRestrictedField) {
                throw new ForbiddenException(
                        "forbidden: assignees may only update task status. " +
                        "Title, description, priority, assignee, and due date can only be changed " +
                        "by the project owner or task creator.");
            }
        }

        // 7. Apply the permitted update and persist
        taskMapper.applyUpdate(task, req);
        TaskEntity updated = taskRepository.saveAndFlush(task);
        log.info("Task updated successfully. TaskId: {} by UserId: {}", taskId, userId);
        return taskMapper.toResponse(updated);
    }

    // ── Delete ───────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public void delete(UUID userId, UUID taskId) {
        // 1. Fetch task — 404 before access check
        TaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("task not found"));

        // 2. Fetch parent project for owner check (FK guarantees it exists)
        ProjectEntity project = projectRepository.findById(task.getProjectId())
                .orElseThrow(() -> new BadRequestException("associated project not found"));

        // 3. Allowed: project owner OR task creator
        boolean isOwner   = project.getOwnerId().equals(userId);
        boolean isCreator = task.getCreatorId().equals(userId);
        if (!isOwner && !isCreator) {
            throw new ForbiddenException("forbidden: only project owner or task creator can delete");
        }

        taskRepository.delete(task);
        log.info("Task deleted successfully. TaskId: {} by UserId: {}", taskId, userId);
    }

    // ── Stats ────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public ProjectStatsResponse getStatsByProject(UUID userId, UUID projectId) {
        // 1. Project must exist
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("project not found"));

        // 2. Authorisation: owner OR assignee OR creator (same triplet as listByProject)
        if (!isProjectParticipant(userId, project, projectId)) {
            throw new ForbiddenException("forbidden: access denied for this project");
        }

        // 3. Aggregate by status and by assignee
        log.debug("Fetching stats for ProjectId: {} by UserId: {}", projectId, userId);
        List<Object[]> statusRows   = taskRepository.getStatusCountsByProjectId(projectId);
        List<Object[]> assigneeRows = taskRepository.getAssigneeCountsByProjectId(projectId);
        return taskMapper.toStatsResponse(statusRows, assigneeRows);
    }

    // ── Shared helpers ───────────────────────────────────────────────────────

    /**
     * Returns true if userId has any participation role in the project:
     *   - Is the project owner, OR
     *   - Has at least one task assigned in the project, OR
     *   - Has created at least one task in the project.
     *
     * EXIT-short-circuits after the first positive match for minimal DB round-trips.
     */
    private boolean isProjectParticipant(UUID userId, ProjectEntity project, UUID projectId) {
        if (project.getOwnerId().equals(userId)) return true;
        if (taskRepository.existsByProjectIdAndAssigneeId(projectId, userId)) return true;
        return taskRepository.existsByProjectIdAndCreatorId(projectId, userId);
    }
}
