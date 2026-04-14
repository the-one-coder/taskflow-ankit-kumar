package com.ms.task.management.service;

import com.ms.task.management.dto.request.CreateProjectRequest;
import com.ms.task.management.dto.request.UpdateProjectRequest;
import com.ms.task.management.dto.response.ProjectDetailResponse;
import com.ms.task.management.dto.response.ProjectListResponse;
import com.ms.task.management.dto.response.ProjectResponse;

import java.util.UUID;

public interface ProjectService {
    ProjectResponse       create(UUID ownerId, CreateProjectRequest req);
    ProjectListResponse   listForUser(UUID userId);
    ProjectDetailResponse getById(UUID userId, UUID projectId);
    ProjectResponse       update(UUID userId, UUID projectId, UpdateProjectRequest req);
    void                  delete(UUID userId, UUID projectId);
}
