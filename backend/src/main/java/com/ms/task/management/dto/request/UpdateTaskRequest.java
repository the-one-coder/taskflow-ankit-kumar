package com.ms.task.management.dto.request;

import com.ms.task.management.entity.TaskPriority;
import com.ms.task.management.entity.TaskStatus;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

/**
 * PATCH /tasks/{id} request body — all fields are optional.
 * Null means "do not change this field" (true PATCH semantics).
 *
 * Validation note:
 *   {@code @Size(min = 1)} allows null (field omitted) but rejects empty strings ("").
 *   Without this, a caller could send {@code {"title": ""}} and corrupt the task title.
 *   {@code @NotBlank} is intentionally NOT used because it rejects null, which would
 *   force callers to include every field on every PATCH — breaking PATCH semantics.
 *
 *   These constraints only fire when {@code @Valid} is present on the controller
 *   parameter. See {@link com.ms.task.management.controller.TaskController#update}.
 *
 * Field-level write permissions (enforced in service layer, not here):
 *   - Owner / Creator : all fields below
 *   - Assignee only   : status only; all other fields will yield 403
 */
@Data
public class UpdateTaskRequest {

    @Size(min = 1, message = "title must not be empty if provided")
    private String title;

    @Size(min = 1, message = "description must not be empty if provided")
    private String description;

    private TaskStatus   status;
    private TaskPriority priority;
    private UUID         assigneeId;
    private LocalDate    dueDate;
}
