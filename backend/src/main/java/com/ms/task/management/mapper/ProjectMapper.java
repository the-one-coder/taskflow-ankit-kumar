package com.ms.task.management.mapper;

import com.ms.task.management.dto.request.CreateProjectRequest;
import com.ms.task.management.dto.response.ProjectDetailResponse;
import com.ms.task.management.dto.response.ProjectResponse;
import com.ms.task.management.dto.response.TaskResponse;
import com.ms.task.management.entity.ProjectEntity;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class ProjectMapper {

    public ProjectEntity toEntity(CreateProjectRequest req, UUID ownerId) {
        return ProjectEntity.builder()
                .name(req.getName())
                .description(req.getDescription())
                .ownerId(ownerId)
                .build();
    }

    public ProjectResponse toResponse(ProjectEntity entity) {
        return new ProjectResponse(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getOwnerId(),
                entity.getCreatedAt());
    }

    public ProjectDetailResponse toDetailResponse(ProjectEntity entity, List<TaskResponse> tasks) {
        return new ProjectDetailResponse(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getOwnerId(),
                entity.getCreatedAt(),
                tasks);
    }
}
