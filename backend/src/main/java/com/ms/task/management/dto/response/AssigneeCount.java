package com.ms.task.management.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class AssigneeCount {
    private UUID assigneeId; // null means unassigned tasks
    private long count;
}
