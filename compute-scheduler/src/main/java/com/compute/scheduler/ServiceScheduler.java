package com.compute.scheduler;

import com.compute.model.ComputeType;
import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.KeyConventions;
import com.compute.model.ServiceDefinition;
import com.compute.workflow.runtime.WorkflowEngine;
import com.compute.workflows.ServiceContext;

import java.util.concurrent.CompletableFuture;

public final class ServiceScheduler implements ComputeScheduler {
    private final WorkflowEngine engine;
    private final DefinitionLoader definitions;
    private final InstanceRepository repository;
    private final String namespace;

    public ServiceScheduler(
            WorkflowEngine engine,
            DefinitionLoader definitions,
            InstanceRepository repository,
            String namespace) {
        this.engine = engine;
        this.definitions = definitions;
        this.repository = repository;
        this.namespace = namespace;
    }

    @Override
    public ComputeType type() {
        return ComputeType.SERVICE;
    }

    @Override
    public CompletableFuture<Void> start(String id) {
        return fire(id, "START");
    }

    @Override
    public CompletableFuture<Void> stop(String id) {
        return fire(id, "STOP");
    }

    @Override
    public CompletableFuture<Void> restart(String id) {
        return fire(id, "RESTART");
    }

    private CompletableFuture<Void> fire(String id, String event) {
        ServiceDefinition def = definitions.getService(id);
        String key = KeyConventions.instService(id);
        InstanceRecord record = repository.find(key).orElseGet(() -> {
            InstanceRecord created = InstanceRecord.create(id, ComputeType.SERVICE, "service-lifecycle", "PENDING");
            repository.save(created, key);
            return created;
        });
        String wfId = "service:" + id;
        ServiceContext ctx = new ServiceContext(key, def, namespace);
        engine.getOrCreateInstance(wfId, "service-lifecycle", ctx, ServiceContext.class);

        String wfEvent = resolveEvent(record.state(), event);
        return engine.sendEvent(wfId, wfEvent, ServiceContext.class)
                .thenApply(v -> {
                    repository.save(record.withState(mapState(wfEvent)), key);
                    return null;
                });
    }

    private static String resolveEvent(String currentState, String action) {
        if ("RESTART".equals(action)) {
            return "RESTART";
        }
        if ("STOP".equals(action)) {
            return "STOP";
        }
        if ("PENDING".equals(currentState) || "STOPPED".equals(currentState)) {
            return "STOPPED".equals(currentState) ? "START" : "DEPLOY";
        }
        return "START";
    }

    private static String mapState(String event) {
        return switch (event) {
            case "DEPLOY", "START", "RESTART" -> "RUNNING";
            case "STOP" -> "STOPPED";
            default -> "PENDING";
        };
    }
}
