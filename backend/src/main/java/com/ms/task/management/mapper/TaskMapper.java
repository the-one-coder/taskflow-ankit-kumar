package com.ms.task.management.mapper;

import com.ms.task.management.dto.request.CreateTaskRequest;
import com.ms.task.management.dto.request.UpdateTaskRequest;
import com.ms.task.management.dto.response.AssigneeCount;
import com.ms.task.management.dto.response.ProjectStatsResponse;
import com.ms.task.management.dto.response.TaskResponse;
import com.ms.task.management.entity.TaskEntity;
import com.ms.task.management.entity.TaskPriority;
import com.ms.task.management.entity.TaskStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class TaskMapper {

    public TaskEntity toEntity(CreateTaskRequest req, UUID projectId, UUID creatorId) {
        return TaskEntity.builder()
                .title(req.getTitle())
                .description(req.getDescription())
                .status(TaskStatus.TODO)                               // always starts as todo
                .priority(req.getPriority() != null
                        ? req.getPriority() : TaskPriority.MEDIUM)    // default medium
                .projectId(projectId)
                .creatorId(creatorId)
                .assigneeId(req.getAssigneeId())
                .dueDate(req.getDueDate())
                .build();
    }

    /**
     * Applies PATCH semantics — only updates non-null fields.
     * Mutates the entity in-place; caller is responsible for saving.
     */
    public void applyUpdate(TaskEntity task, UpdateTaskRequest req) {
        if (req.getTitle()       != null) task.setTitle(req.getTitle());
        if (req.getDescription() != null) task.setDescription(req.getDescription());
        if (req.getStatus()      != null) task.setStatus(req.getStatus());
        if (req.getPriority()    != null) task.setPriority(req.getPriority());
        if (req.getAssigneeId()  != null) task.setAssigneeId(req.getAssigneeId());
        if (req.getDueDate()     != null) task.setDueDate(req.getDueDate());
    }

    public TaskResponse toResponse(TaskEntity entity) {
        return new TaskResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getPriority(),
                entity.getProjectId(),
                entity.getAssigneeId(),
                entity.getCreatorId(),
                entity.getDueDate(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    /**
     * Builds ProjectStatsResponse from raw native SQL aggregation results.
     *
     * Native queries return:
     *   statusRows:   Object[]{ String (status), BigInteger (count) }
     *   assigneeRows: Object[]{ UUID (nullable assignee_id), BigInteger (count) }
     */
    public ProjectStatsResponse toStatsResponse(
            List<Object[]> statusRows, List<Object[]> assigneeRows) {

        long todo = 0, inProgress = 0, done = 0;

        for (Object[] row : statusRows) {
            TaskStatus status = TaskStatus.fromValue((String) row[0]);
            long count = ((Number) row[1]).longValue();
            switch (status) {
                case TODO        -> todo       = count;
                case IN_PROGRESS -> inProgress = count;
                case DONE        -> done       = count;
            }
        }

        List<AssigneeCount> byAssignee = new ArrayList<>();
        for (Object[] row : assigneeRows) {
            UUID assigneeId = row[0] != null ? (UUID) row[0] : null;
            long count = ((Number) row[1]).longValue();
            byAssignee.add(new AssigneeCount(assigneeId, count));
        }

        return new ProjectStatsResponse(todo + inProgress + done, todo, inProgress, done, byAssignee);
    }
}
