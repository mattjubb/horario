package com.compute.workflow.runtime;

import com.compute.workflow.TransitionDefinition;
import com.compute.workflow.WorkflowDefinition;
import com.compute.workflow.WorkflowDefinitionScanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class WorkflowEngine {
    private static final Logger log = LoggerFactory.getLogger(WorkflowEngine.class);

    private final Map<String, WorkflowDefinition> definitions = new ConcurrentHashMap<>();
    private final Map<String, Object> workflowHosts = new ConcurrentHashMap<>();
    private final WorkflowInstanceStore instanceStore;
    private final ExecutorService executor;
    private final WorkflowDefinitionScanner scanner = new WorkflowDefinitionScanner();

    public WorkflowEngine(WorkflowInstanceStore instanceStore) {
        this(instanceStore, Executors.newVirtualThreadPerTaskExecutor());
    }

    public WorkflowEngine(WorkflowInstanceStore instanceStore, ExecutorService executor) {
        this.instanceStore = Objects.requireNonNull(instanceStore);
        this.executor = Objects.requireNonNull(executor);
    }

    public void register(Class<?> workflowClass, Object host) {
        WorkflowDefinition definition = scanner.scan(workflowClass);
        definitions.put(definition.id(), definition);
        workflowHosts.put(definition.id(), host);
    }

    public WorkflowDefinition definition(String workflowId) {
        WorkflowDefinition definition = definitions.get(workflowId);
        if (definition == null) {
            throw new IllegalArgumentException("Unknown workflow: " + workflowId);
        }
        return definition;
    }

    public <T> WorkflowInstance<T> createInstance(
            String instanceId,
            String workflowId,
            T context,
            Class<T> contextType) {
        return getOrCreateInstance(instanceId, workflowId, context, contextType);
    }

    public <T> WorkflowInstance<T> getOrCreateInstance(
            String instanceId,
            String workflowId,
            T context,
            Class<T> contextType) {
        return instanceStore.get(instanceId, contextType).orElseGet(() -> {
            WorkflowDefinition definition = definition(workflowId);
            WorkflowInstance<T> instance = new WorkflowInstance<>(
                    instanceId,
                    workflowId,
                    definition.initialState(),
                    context);
            instanceStore.save(instance);
            return instance;
        });
    }

    public <T> CompletableFuture<Void> sendEvent(String instanceId, String event, Class<T> contextType) {
        return CompletableFuture.supplyAsync(() -> {
            WorkflowInstance<T> instance = instanceStore
                    .get(instanceId, contextType)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown instance: " + instanceId));
            WorkflowDefinition definition = definition(instance.workflowId());
            TransitionDefinition transition = definition
                    .findTransition(instance.currentState(), event)
                    .orElseThrow(() -> new IllegalStateException(
                            "No transition for state=" + instance.currentState() + " event=" + event));
            return transition;
        }, executor).thenCompose(transition -> {
            WorkflowInstance<T> instance = instanceStore
                    .get(instanceId, contextType)
                    .orElseThrow();
            WorkflowDefinition definition = definition(instance.workflowId());
            Object host = workflowHosts.get(definition.id());
            return invokeTransition(host, transition, instance.context())
                    .thenAccept(v -> {
                        instance.setCurrentState(transition.to());
                        instance.setLastError(null);
                        instanceStore.save(instance);
                        log.info("Instance {} transitioned to {} on {}", instanceId, transition.to(), event);
                    })
                    .exceptionally(ex -> {
                        instance.setLastError(ex.getMessage());
                        instanceStore.save(instance);
                        throw new RuntimeException(ex);
                    });
        });
    }

    @SuppressWarnings("unchecked")
    private CompletableFuture<Void> invokeTransition(Object host, TransitionDefinition transition, Object context) {
        Method method = transition.method();
        try {
            CompletableFuture<?> future = (CompletableFuture<?>) method.invoke(host, context);
            return future.thenApply(v -> null);
        } catch (Exception e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    public void shutdown() {
        executor.shutdown();
    }
}
