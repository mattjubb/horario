package com.compute.workflow.runtime;

import java.time.Instant;
import java.util.Objects;

public final class WorkflowInstance<T> {
    private final String id;
    private final String workflowId;
    private String currentState;
    private T context;
    private String lastError;
    private Instant updatedAt;

    public WorkflowInstance(String id, String workflowId, String currentState, T context) {
        this.id = Objects.requireNonNull(id);
        this.workflowId = Objects.requireNonNull(workflowId);
        this.currentState = Objects.requireNonNull(currentState);
        this.context = context;
        this.updatedAt = Instant.now();
    }

    public String id() {
        return id;
    }

    public String workflowId() {
        return workflowId;
    }

    public String currentState() {
        return currentState;
    }

    public void setCurrentState(String currentState) {
        this.currentState = currentState;
        this.updatedAt = Instant.now();
    }

    public T context() {
        return context;
    }

    public void setContext(T context) {
        this.context = context;
        this.updatedAt = Instant.now();
    }

    public String lastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
        this.updatedAt = Instant.now();
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
