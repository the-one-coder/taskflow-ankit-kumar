package com.ms.task.management.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Data
@AllArgsConstructor
public class ProjectDetailResponse {
    private UUID id;
    private String name;
    private String description;
    private UUID ownerId;
    private OffsetDateTime createdAt;
    private List<TaskResponse> tasks;
}
