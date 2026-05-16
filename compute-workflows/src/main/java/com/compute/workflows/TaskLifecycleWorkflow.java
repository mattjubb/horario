package com.compute.workflows;

import com.compute.ocp.JobOperations;
import com.compute.workflow.Transition;
import com.compute.workflow.Workflow;
import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.KeyConventions;
import com.compute.model.ResourceSpec;
import com.compute.model.SubtaskRequest;

import java.util.concurrent.CompletableFuture;

@Workflow(id = "task-lifecycle", initialState = "ACCEPTED")
public final class TaskLifecycleWorkflow {
    private final JobOperations jobs;
    private final InstanceRepository repository;

    public TaskLifecycleWorkflow(JobOperations jobs, InstanceRepository repository) {
        this.jobs = jobs;
        this.repository = repository;
    }

    @Transition(from = "ACCEPTED", to = "DISPATCHING", on = "DISPATCH")
    public CompletableFuture<Void> dispatch(TaskContext ctx) {
        CompletableFuture<?>[] futures = ctx.request().subtasks().stream()
                .map(st -> dispatchSubtask(ctx, st))
                .toArray(CompletableFuture[]::new);
        return CompletableFuture.allOf(futures).thenRun(() -> updateTask(ctx, "DISPATCHING"));
    }

    @Transition(from = "DISPATCHING", to = "AGGREGATING", on = "ALL_DISPATCHED")
    public CompletableFuture<Void> allDispatched(TaskContext ctx) {
        return CompletableFuture.runAsync(() -> updateTask(ctx, "AGGREGATING"));
    }

    @Transition(from = "AGGREGATING", to = "COMPLETED", on = "COMPLETE")
    public CompletableFuture<Void> complete(TaskContext ctx) {
        return CompletableFuture.runAsync(() -> updateTask(ctx, "COMPLETED"));
    }

    @Transition(from = "DISPATCHING", to = "FAILED", on = "FAIL")
    public CompletableFuture<Void> fail(TaskContext ctx) {
        return CompletableFuture.runAsync(() -> updateTask(ctx, "FAILED"));
    }

    private CompletableFuture<Void> dispatchSubtask(TaskContext ctx, SubtaskRequest st) {
        String key = KeyConventions.instSubtask(ctx.taskId(), st.id());
        InstanceRecord sub = InstanceRecord.create(st.id(), com.compute.model.ComputeType.TASK,
                "task-subtask", "PENDING");
        repository.save(sub, key);
        return jobs.runSubtask(
                        ctx.taskId(),
                        st.id(),
                        st.workloadClass(),
                        st.jar(),
                        st.args(),
                        st.env(),
                        ResourceSpec.DEFAULT)
                .thenAccept(job -> {
                    repository.save(sub.withState("RUNNING"), key);
                    if (job == null) {
                        repository.save(sub.withState("SUCCEEDED"), key);
                    }
                })
                .thenApply(v -> null);
    }

    private void updateTask(TaskContext ctx, String state) {
        repository.save(
                repository.find(ctx.instanceKey())
                        .orElse(InstanceRecord.create(ctx.taskId(), com.compute.model.ComputeType.TASK,
                                "task-lifecycle", state))
                        .withState(state),
                ctx.instanceKey());
    }
}
