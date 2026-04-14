package com.ms.task.management.service.impl;

import com.ms.task.management.dto.request.CreateProjectRequest;
import com.ms.task.management.dto.request.UpdateProjectRequest;
import com.ms.task.management.dto.response.ProjectDetailResponse;
import com.ms.task.management.dto.response.ProjectListResponse;
import com.ms.task.management.dto.response.ProjectResponse;
import com.ms.task.management.dto.response.TaskResponse;
import com.ms.task.management.entity.ProjectEntity;
import com.ms.task.management.exception.ForbiddenException;
import com.ms.task.management.exception.ResourceNotFoundException;
import com.ms.task.management.mapper.ProjectMapper;
import com.ms.task.management.mapper.TaskMapper;
import com.ms.task.management.repository.ProjectRepository;
import com.ms.task.management.repository.TaskRepository;
import com.ms.task.management.service.ProjectService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final TaskRepository    taskRepository;
    private final ProjectMapper     projectMapper;
    private final TaskMapper        taskMapper;

    @Override
    @Transactional
    public ProjectResponse create(UUID ownerId, CreateProjectRequest req) {
        ProjectEntity saved = projectRepository.saveAndFlush(projectMapper.toEntity(req, ownerId));
        log.info("Project created successfully. ProjectId: {}, OwnerId: {}", saved.getId(), ownerId);
        return projectMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectListResponse listForUser(UUID userId) {
        log.debug("Fetching projects for UserId: {}", userId);
        List<ProjectResponse> projects = projectRepository
                .findProjectsAccessibleToUser(userId)
                .stream()
                .map(projectMapper::toResponse)
                .collect(Collectors.toList());
        log.debug("Found {} projects for UserId: {}", projects.size(), userId);
        return new ProjectListResponse(projects);
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectDetailResponse getById(UUID userId, UUID projectId) {
        // 1. Fetch the project — 404 if not found (before auth check to avoid leaking existence)
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("project not found"));

        // 2. Authorisation: owner OR has at least one task assigned in this project
        if (!project.getOwnerId().equals(userId)) {
            boolean isAssignee = taskRepository.existsByProjectIdAndAssigneeId(projectId, userId);
            if (!isAssignee) {
                throw new ForbiddenException("forbidden: access denied to this project");
            }
        }

        // 3. Fetch all tasks in this project (no filters)
        List<TaskResponse> tasks = taskRepository.findByProjectFilters(projectId, null, null)
                .stream()
                .map(taskMapper::toResponse)
                .collect(Collectors.toList());

        log.debug("Fetched project details for ProjectId: {} by UserId: {}", projectId, userId);
        return projectMapper.toDetailResponse(project, tasks);
    }

    @Override
    @Transactional
    public ProjectResponse update(UUID userId, UUID projectId, UpdateProjectRequest req) {
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("project not found"));

        if (!project.getOwnerId().equals(userId)) {
            throw new ForbiddenException("forbidden: only owner can update project");
        }

        // PATCH semantics — only update provided fields
        if (req.getName()        != null) project.setName(req.getName());
        if (req.getDescription() != null) project.setDescription(req.getDescription());

        log.info("Project updated successfully. ProjectId: {} by UserId: {}", projectId, userId);
        return projectMapper.toResponse(projectRepository.saveAndFlush(project));
    }

    @Override
    @Transactional
    public void delete(UUID userId, UUID projectId) {
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("project not found"));

        if (!project.getOwnerId().equals(userId)) {
            throw new ForbiddenException("forbidden: only owner can delete project");
        }

        // ON DELETE CASCADE in the schema removes all tasks automatically
        projectRepository.delete(project);
        log.info("Project deleted successfully. ProjectId: {} by UserId: {}", projectId, userId);
    }
}
