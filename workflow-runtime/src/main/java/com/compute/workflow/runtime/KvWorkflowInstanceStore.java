package com.compute.workflow.runtime;

import com.compute.kv.KeyValueStore;
import com.compute.model.JsonMapper;
import com.fasterxml.jackson.core.type.TypeReference;

import java.util.Map;
import java.util.Optional;

public final class KvWorkflowInstanceStore implements WorkflowInstanceStore {
    private static final String PREFIX = "wf:inst:";

    private final KeyValueStore kv;

    public KvWorkflowInstanceStore(KeyValueStore kv) {
        this.kv = kv;
    }

    @Override
    public <T> Optional<WorkflowInstance<T>> get(String instanceId, Class<T> contextType) {
        return kv.get(key(instanceId)).map(bytes -> deserialize(bytes, contextType));
    }

    @Override
    public <T> void save(WorkflowInstance<T> instance) {
        try {
            Map<String, Object> payload = Map.of(
                    "id", instance.id(),
                    "workflowId", instance.workflowId(),
                    "currentState", instance.currentState(),
                    "context", instance.context(),
                    "lastError", instance.lastError() != null ? instance.lastError() : "",
                    "updatedAt", instance.updatedAt().toString());
            kv.put(key(instance.id()), JsonMapper.get().writeValueAsBytes(payload));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to save workflow instance", e);
        }
    }

    private static String key(String instanceId) {
        return PREFIX + instanceId;
    }

    @SuppressWarnings("unchecked")
    private <T> WorkflowInstance<T> deserialize(byte[] bytes, Class<T> contextType) {
        try {
            Map<String, Object> map = JsonMapper.get().readValue(bytes, new TypeReference<>() {});
            T context = JsonMapper.get().convertValue(map.get("context"), contextType);
            WorkflowInstance<T> instance = new WorkflowInstance<>(
                    (String) map.get("id"),
                    (String) map.get("workflowId"),
                    (String) map.get("currentState"),
                    context);
            Object err = map.get("lastError");
            if (err != null && !err.toString().isBlank()) {
                instance.setLastError(err.toString());
            }
            return instance;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to deserialize workflow instance", e);
        }
    }
}
