package com.ms.task.management.service;

import com.ms.task.management.dto.request.CreateTaskRequest;
import com.ms.task.management.dto.request.UpdateTaskRequest;
import com.ms.task.management.dto.response.ProjectStatsResponse;
import com.ms.task.management.dto.response.TaskListResponse;
import com.ms.task.management.dto.response.TaskResponse;
import com.ms.task.management.entity.TaskStatus;

import java.util.UUID;

public interface TaskService {
    TaskResponse       create(UUID projectId, UUID creatorId, CreateTaskRequest req);
    /**
     * Lists tasks in a project. Only accessible to the project owner, users who have
     * at least one task assigned in the project, or users who created at least one task
     * in the project. This enforces need-to-know access — only concerned parties see tasks.
     */
    TaskListResponse   listByProject(UUID userId, UUID projectId, TaskStatus status, UUID assigneeId);
    /** Returns all tasks assigned to the given user across all projects. */
    TaskListResponse   listMyTasks(UUID userId, TaskStatus status);
    TaskResponse       update(UUID userId, UUID taskId, UpdateTaskRequest req);
    void               delete(UUID userId, UUID taskId);
    ProjectStatsResponse getStatsByProject(UUID userId, UUID projectId);
}
