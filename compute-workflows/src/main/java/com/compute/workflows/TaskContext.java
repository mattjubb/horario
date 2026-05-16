package com.compute.workflows;

import com.compute.model.TaskRequest;

import java.util.List;

public record TaskContext(
        String taskId,
        String instanceKey,
        TaskRequest request,
        String namespace,
        List<String> subtaskIds
) {}
