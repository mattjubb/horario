package com.compute.scheduler;

import com.compute.model.ComputeType;
import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.JobDefinition;
import com.compute.model.KeyConventions;
import com.compute.ocp.JobOperations;
import com.compute.workflow.runtime.WorkflowEngine;
import com.compute.workflows.JobContext;
import com.compute.workflows.JobDependencyResolver;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class JobScheduler implements ComputeScheduler {
    private final WorkflowEngine engine;
    private final DefinitionLoader definitions;
    private final InstanceRepository repository;
    private final JobOperations jobOperations;
    private final JobDependencyResolver dependencyResolver;
    private final String namespace;
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor();

    public JobScheduler(
            WorkflowEngine engine,
            DefinitionLoader definitions,
            InstanceRepository repository,
            JobOperations jobOperations,
            JobDependencyResolver dependencyResolver,
            String namespace) {
        this.engine = engine;
        this.definitions = definitions;
        this.repository = repository;
        this.jobOperations = jobOperations;
        this.dependencyResolver = dependencyResolver;
        this.namespace = namespace;
        poller.scheduleAtFixedRate(this::pollWaitingJobs, 5, 10, TimeUnit.SECONDS);
    }

    @Override
    public ComputeType type() {
        return ComputeType.JOB;
    }

    @Override
    public CompletableFuture<Void> start(String id) {
        return trigger(id);
    }

    @Override
    public CompletableFuture<Void> stop(String id) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> restart(String id) {
        return trigger(id);
    }

    public CompletableFuture<Void> trigger(String id) {
        JobDefinition def = definitions.getJob(id);
        jobOperations.ensureCronJob(def);
        String runId = UUID.randomUUID().toString().substring(0, 8);
        String key = KeyConventions.instJob(id);
        repository.save(
                InstanceRecord.create(id, ComputeType.JOB, "job-lifecycle", "PENDING").withRunId(runId),
                key);

        String wfId = "job:" + id + ":" + runId;
        JobContext ctx = new JobContext(key, runId, def, namespace);
        engine.getOrCreateInstance(wfId, "job-lifecycle", ctx, JobContext.class);

        if (dependencyResolver.dependenciesMet(def)) {
            return engine.sendEvent(wfId, "RUN", JobContext.class);
        }
        return engine.sendEvent(wfId, "CHECK_DEPS", JobContext.class)
                .thenCompose(v -> engine.sendEvent(wfId, "DEPS_READY", JobContext.class)
                        .exceptionally(ex -> null))
                .thenCompose(v -> engine.sendEvent(wfId, "RUN", JobContext.class));
    }

    private void pollWaitingJobs() {
        for (InstanceRecord record : repository.listByType(ComputeType.JOB)) {
            if (!"WAITING_DEPS".equals(record.state()) && !"PENDING".equals(record.state())) {
                continue;
            }
            try {
                JobDefinition def = definitions.getJob(record.id());
                if (dependencyResolver.dependenciesMet(def) && record.runId() != null) {
                    String wfId = "job:" + record.id() + ":" + record.runId();
                    JobContext ctx = new JobContext(
                            KeyConventions.instJob(record.id()), record.runId(), def, namespace);
                    engine.getOrCreateInstance(wfId, "job-lifecycle", ctx, JobContext.class);
                    engine.sendEvent(wfId, "DEPS_READY", JobContext.class)
                            .thenCompose(x -> engine.sendEvent(wfId, "RUN", JobContext.class));
                }
            } catch (Exception ignored) {
                // definition may not exist yet
            }
        }
    }

    public void shutdown() {
        poller.shutdown();
    }
}
