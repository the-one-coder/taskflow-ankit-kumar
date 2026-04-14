package com.ms.task.management.controller;

import com.ms.task.management.dto.response.ProjectStatsResponse;
import com.ms.task.management.service.TaskService;
import com.ms.task.management.util.AuthContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.concurrent.Callable;

/**
 * Bonus stats endpoint.
 * userId is read from AuthContext (MDC-backed). No HttpServletRequest needed.
 */
@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class StatsController {

    private final TaskService taskService;

    /** GET /projects/{id}/stats */
    @GetMapping("/{id}/stats")
    public Callable<ResponseEntity<ProjectStatsResponse>> getProjectStats(
            @PathVariable UUID id) {
        return () -> ResponseEntity.ok(taskService.getStatsByProject(AuthContext.getUserId(), id));
    }
}
