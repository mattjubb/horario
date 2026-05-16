package com.compute.model;

import java.util.List;
import java.util.Map;

public record TaskRequest(
        String workloadClass,
        String jar,
        List<SubtaskRequest> subtasks,
        Map<String, String> env
) {
    public TaskRequest {
        if (subtasks == null || subtasks.isEmpty()) {
            throw new IllegalArgumentException("Task must have at least one subtask");
        }
        if (env == null) {
            env = Map.of();
        }
    }
}
