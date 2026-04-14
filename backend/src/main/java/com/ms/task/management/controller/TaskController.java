package com.ms.task.management.controller;

import com.ms.task.management.dto.request.CreateTaskRequest;
import com.ms.task.management.dto.request.UpdateTaskRequest;
import com.ms.task.management.dto.response.TaskListResponse;
import com.ms.task.management.dto.response.TaskResponse;
import com.ms.task.management.entity.TaskStatus;
import com.ms.task.management.service.TaskService;
import com.ms.task.management.util.AuthContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.concurrent.Callable;

/**
 * Thin controller for task endpoints.
 * userId is read from AuthContext (MDC-backed). No HttpServletRequest needed.
 *
 * All mutation endpoints use {@code @Valid} so that any constraints defined on
 * the request DTOs are enforced before the service layer is reached, yielding
 * a structured 400 response via {@code GlobalExceptionHandler.handleValidation()}.
 */
@RestController
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    /**
     * GET /tasks — cross-project "my tasks" view.
     * Returns all tasks assigned to the authenticated user, across all projects.
     * Optional ?status= filter. Backed by idx_tasks_assignee_id — single index scan.
     */
    @GetMapping("/tasks")
    public Callable<ResponseEntity<TaskListResponse>> listMyTasks(
            @RequestParam(required = false) TaskStatus status) {
        return () -> ResponseEntity.ok(taskService.listMyTasks(AuthContext.getUserId(), status));
    }

    /**
     * GET /projects/{id}/tasks?status=&assignee=
     *
     * Passes the caller's userId to the service so it can enforce the
     * need-to-know access policy (owner | assignee | creator).
     */
    @GetMapping("/projects/{projectId}/tasks")
    public Callable<ResponseEntity<TaskListResponse>> listByProject(
            @PathVariable UUID projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) UUID assignee) {
        return () -> ResponseEntity.ok(
                taskService.listByProject(AuthContext.getUserId(), projectId, status, assignee));
    }

    /** POST /projects/{id}/tasks */
    @PostMapping("/projects/{projectId}/tasks")
    public Callable<ResponseEntity<TaskResponse>> create(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateTaskRequest body) {
        return () -> ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.create(projectId, AuthContext.getUserId(), body));
    }

    /**
     * PATCH /tasks/{id}
     *
     * {@code @Valid} ensures that if a field is present it satisfies its
     * declared constraints (e.g., {@code @Size(min=1)} on title/description).
     * All fields are optional — only present, non-null fields are applied.
     */
    @PatchMapping("/tasks/{taskId}")
    public Callable<ResponseEntity<TaskResponse>> update(
            @PathVariable UUID taskId,
            @Valid @RequestBody UpdateTaskRequest body) {
        return () -> ResponseEntity.ok(taskService.update(AuthContext.getUserId(), taskId, body));
    }

    /** DELETE /tasks/{id} */
    @DeleteMapping("/tasks/{taskId}")
    public Callable<ResponseEntity<Void>> delete(@PathVariable UUID taskId) {
        return () -> {
            taskService.delete(AuthContext.getUserId(), taskId);
            return ResponseEntity.noContent().build();
        };
    }
}
