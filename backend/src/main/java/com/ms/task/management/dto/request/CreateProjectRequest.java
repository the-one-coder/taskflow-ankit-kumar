package com.ms.task.management.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateProjectRequest {

    @NotBlank(message = "name is required")
    private String name;

    private String description;
}
