package com.compute.scheduler;

import com.compute.model.ComputeType;
import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.KeyConventions;
import com.compute.model.SubtaskRequest;
import com.compute.model.TaskRequest;
import com.compute.workflow.runtime.WorkflowEngine;
import com.compute.workflows.TaskContext;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class TaskScheduler implements ComputeScheduler {
    private final WorkflowEngine engine;
    private final InstanceRepository repository;
    private final String namespace;

    public TaskScheduler(WorkflowEngine engine, InstanceRepository repository, String namespace) {
        this.engine = engine;
        this.repository = repository;
        this.namespace = namespace;
    }

    @Override
    public ComputeType type() {
        return ComputeType.TASK;
    }

    @Override
    public CompletableFuture<Void> start(String id) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> stop(String id) {
        String key = KeyConventions.instTask(id);
        repository.find(key).ifPresent(record ->
                repository.save(record.withState("FAILED"), key));
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> restart(String id) {
        return CompletableFuture.failedFuture(
                new UnsupportedOperationException("Restart not supported for tasks; submit a new task"));
    }

    public CompletableFuture<String> submit(TaskRequest request) {
        String taskId = "task-" + UUID.randomUUID();
        String key = KeyConventions.instTask(taskId);
        repository.save(
                InstanceRecord.create(taskId, ComputeType.TASK, "task-lifecycle", "ACCEPTED"),
                key);

        List<String> subtaskIds = request.subtasks().stream().map(SubtaskRequest::id).toList();
        TaskContext ctx = new TaskContext(taskId, key, request, namespace, subtaskIds);
        String wfId = "task:" + taskId;
        engine.getOrCreateInstance(wfId, "task-lifecycle", ctx, TaskContext.class);

        return engine.sendEvent(wfId, "DISPATCH", TaskContext.class)
                .thenCompose(v -> engine.sendEvent(wfId, "ALL_DISPATCHED", TaskContext.class))
                .thenCompose(v -> pollSubtasks(taskId, key, wfId))
                .thenApply(v -> taskId);
    }

    private CompletableFuture<Void> pollSubtasks(String taskId, String key, String wfId) {
        return CompletableFuture.runAsync(() -> {
            boolean allDone = true;
            boolean anyFailed = false;
            for (String subId : listSubtaskKeys(taskId)) {
                String subKey = KeyConventions.instSubtask(taskId, subId);
                InstanceRecord sub = repository.find(subKey).orElse(null);
                if (sub == null || "RUNNING".equals(sub.state()) || "PENDING".equals(sub.state())) {
                    allDone = false;
                }
                if (sub != null && "FAILED".equals(sub.state())) {
                    anyFailed = true;
                }
            }
            if (anyFailed) {
                engine.sendEvent(wfId, "FAIL", TaskContext.class);
                return;
            }
            if (allDone) {
                engine.sendEvent(wfId, "COMPLETE", TaskContext.class);
                repository.save(repository.find(key).orElseThrow().withState("COMPLETED"), key);
            }
        });
    }

    private List<String> listSubtaskKeys(String taskId) {
        return repository.listByPrefix(KeyConventions.instSubtask(taskId, ""))
                .stream()
                .map(InstanceRecord::id)
                .toList();
    }
}
