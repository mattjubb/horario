package com.compute.workflows;

import com.compute.ocp.JobOperations;
import com.compute.workflow.Transition;
import com.compute.workflow.Workflow;
import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.KeyConventions;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Workflow(id = "job-lifecycle", initialState = "PENDING")
public final class JobLifecycleWorkflow {
    private final JobOperations jobs;
    private final InstanceRepository repository;
    private final JobDependencyResolver dependencyResolver;

    public JobLifecycleWorkflow(
            JobOperations jobs,
            InstanceRepository repository,
            JobDependencyResolver dependencyResolver) {
        this.jobs = jobs;
        this.repository = repository;
        this.dependencyResolver = dependencyResolver;
    }

    @Transition(from = "PENDING", to = "WAITING_DEPS", on = "CHECK_DEPS")
    public CompletableFuture<Void> checkDeps(JobContext ctx) {
        return CompletableFuture.runAsync(() -> {
            if (dependencyResolver.dependenciesMet(ctx.definition())) {
                updateRun(ctx, "READY");
            } else {
                updateRun(ctx, "WAITING_DEPS");
            }
        });
    }

    @Transition(from = "WAITING_DEPS", to = "PENDING", on = "DEPS_READY")
    public CompletableFuture<Void> depsReady(JobContext ctx) {
        return CompletableFuture.runAsync(() -> updateRun(ctx, "PENDING"));
    }

    @Transition(from = "PENDING", to = "RUNNING", on = "RUN")
    public CompletableFuture<Void> run(JobContext ctx) {
        String runId = ctx.runId() != null ? ctx.runId() : UUID.randomUUID().toString().substring(0, 8);
        return jobs.runOnce(ctx.definition(), runId).thenAccept(job -> {
            String key = runKey(ctx, runId);
            InstanceRecord record = InstanceRecord.create(ctx.definition().id(),
                    com.compute.model.ComputeType.JOB, "job-lifecycle", "RUNNING").withRunId(runId);
            repository.save(record, key);
            repository.save(record.withState("RUNNING"), KeyConventions.instJob(ctx.definition().id()));
        });
    }

    @Transition(from = "RUNNING", to = "SUCCEEDED", on = "COMPLETE")
    public CompletableFuture<Void> complete(JobContext ctx) {
        return CompletableFuture.runAsync(() -> {
            updateRun(ctx, "SUCCEEDED");
            repository.save(
                    InstanceRecord.create(ctx.definition().id(),
                            com.compute.model.ComputeType.JOB, "job-lifecycle", "SUCCEEDED"),
                    KeyConventions.instJob(ctx.definition().id()));
        });
    }

    @Transition(from = "RUNNING", to = "FAILED", on = "FAIL")
    public CompletableFuture<Void> fail(JobContext ctx) {
        return CompletableFuture.runAsync(() -> {
            updateRun(ctx, "FAILED");
            repository.save(
                    InstanceRecord.create(ctx.definition().id(),
                            com.compute.model.ComputeType.JOB, "job-lifecycle", "FAILED"),
                    KeyConventions.instJob(ctx.definition().id()));
        });
    }

    private void updateRun(JobContext ctx, String state) {
        String runId = ctx.runId() != null ? ctx.runId() : "latest";
        String key = runKey(ctx, runId);
        repository.find(key).ifPresentOrElse(
                r -> repository.save(r.withState(state), key),
                () -> repository.save(InstanceRecord.create(ctx.definition().id(),
                        com.compute.model.ComputeType.JOB, "job-lifecycle", state).withRunId(runId), key));
    }

    private static String runKey(JobContext ctx, String runId) {
        return KeyConventions.instJobRun(ctx.definition().id(), runId);
    }
}
