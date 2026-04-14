package com.ms.task.management.dto.request;

import com.ms.task.management.entity.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class CreateTaskRequest {

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    /** Defaults to MEDIUM in TaskMapper if not provided. */
    private TaskPriority priority;

    private UUID assigneeId;

    private LocalDate dueDate;
}
