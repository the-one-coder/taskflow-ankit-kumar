package com.ms.task.management.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class ProjectStatsResponse {
    private long total;
    private long todo;
    private long inProgress;
    private long done;
    private List<AssigneeCount> byAssignee;
}
