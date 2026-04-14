package com.ms.task.management.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * PATCH /projects/{id} request body — all fields are optional.
 * Null means "do not change this field" (true PATCH semantics).
 *
 * Validation note:
 *   {@code @Size(min = 1)} allows null (field omitted) but rejects empty strings ("").
 *   Without this, a caller could send {@code {"name": ""}} and silently wipe the name.
 *   {@code @NotBlank} is intentionally NOT used here because it rejects null, which
 *   would force every PATCH to include the field — breaking PATCH semantics.
 *
 *   These constraints only fire when {@code @Valid} is present on the controller
 *   parameter. See {@link com.ms.task.management.controller.ProjectController#update}.
 */
@Data
public class UpdateProjectRequest {

    @Size(min = 1, message = "name must not be empty if provided")
    private String name;

    private String description;
}
