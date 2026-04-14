package com.ms.task.management.controller;

import com.ms.task.management.dto.request.CreateProjectRequest;
import com.ms.task.management.dto.request.UpdateProjectRequest;
import com.ms.task.management.dto.response.ProjectDetailResponse;
import com.ms.task.management.dto.response.ProjectListResponse;
import com.ms.task.management.dto.response.ProjectResponse;
import com.ms.task.management.service.ProjectService;
import com.ms.task.management.util.AuthContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.Callable;

/**
 * Thin controller — all business logic is in ProjectService.
 * userId is read from AuthContext (MDC-backed), propagated to the executor thread
 * by the TaskDecorator in AsyncConfig. No HttpServletRequest needed.
 */
@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @GetMapping
    public Callable<ResponseEntity<ProjectListResponse>> list() {
        return () -> ResponseEntity.ok(projectService.listForUser(AuthContext.getUserId()));
    }

    @PostMapping
    public Callable<ResponseEntity<ProjectResponse>> create(
            @Valid @RequestBody CreateProjectRequest body) {
        return () -> ResponseEntity.status(HttpStatus.CREATED)
                .body(projectService.create(AuthContext.getUserId(), body));
    }

    @GetMapping("/{id}")
    public Callable<ResponseEntity<ProjectDetailResponse>> getById(@PathVariable java.util.UUID id) {
        return () -> ResponseEntity.ok(projectService.getById(AuthContext.getUserId(), id));
    }

    /**
     * PATCH /projects/{id}
     *
     * {@code @Valid} is present so that any constraints on {@link UpdateProjectRequest}
     * (e.g., {@code @Size(min=1)} on name) are enforced and return a structured 400
     * via {@code GlobalExceptionHandler.handleValidation()} before the service is reached.
     * Without {@code @Valid}, constraint annotations on the DTO have no effect.
     */
    @PatchMapping("/{id}")
    public Callable<ResponseEntity<ProjectResponse>> update(
            @PathVariable java.util.UUID id,
            @Valid @RequestBody UpdateProjectRequest body) {
        return () -> ResponseEntity.ok(projectService.update(AuthContext.getUserId(), id, body));
    }

    @DeleteMapping("/{id}")
    public Callable<ResponseEntity<Void>> delete(@PathVariable java.util.UUID id) {
        return () -> {
            projectService.delete(AuthContext.getUserId(), id);
            return ResponseEntity.noContent().build();
        };
    }
}
