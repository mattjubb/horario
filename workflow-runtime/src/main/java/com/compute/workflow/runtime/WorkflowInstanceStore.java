package com.compute.workflow.runtime;

import java.util.Optional;

public interface WorkflowInstanceStore {
    <T> Optional<WorkflowInstance<T>> get(String instanceId, Class<T> contextType);

    <T> void save(WorkflowInstance<T> instance);
}
