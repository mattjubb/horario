package com.compute.workflows;

import com.compute.model.JobDefinition;

public record JobContext(
        String instanceKey,
        String runId,
        JobDefinition definition,
        String namespace
) {}
