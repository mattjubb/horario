package com.compute.model;

import java.time.Instant;

public record InstanceRecord(
        String id,
        ComputeType type,
        String workflowId,
        String state,
        String lastError,
        Instant createdAt,
        Instant updatedAt,
        int observedReplicas,
        int desiredReplicas,
        String runId
) {
    public static InstanceRecord create(String id, ComputeType type, String workflowId, String state) {
        Instant now = Instant.now();
        return new InstanceRecord(id, type, workflowId, state, null, now, now, 0, 0, null);
    }

    public InstanceRecord withState(String newState) {
        return new InstanceRecord(
                id, type, workflowId, newState, lastError, createdAt, Instant.now(),
                observedReplicas, desiredReplicas, runId);
    }

    public InstanceRecord withError(String error) {
        return new InstanceRecord(
                id, type, workflowId, state, error, createdAt, Instant.now(),
                observedReplicas, desiredReplicas, runId);
    }

    public InstanceRecord withReplicas(int observed, int desired) {
        return new InstanceRecord(
                id, type, workflowId, state, lastError, createdAt, Instant.now(),
                observed, desired, runId);
    }

    public InstanceRecord withRunId(String newRunId) {
        return new InstanceRecord(
                id, type, workflowId, state, lastError, createdAt, Instant.now(),
                observedReplicas, desiredReplicas, newRunId);
    }
}
