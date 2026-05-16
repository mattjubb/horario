package com.compute.workflows;

import com.compute.ocp.DeploymentOperations;
import com.compute.workflow.Transition;
import com.compute.workflow.Workflow;
import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.KeyConventions;

import java.util.concurrent.CompletableFuture;

@Workflow(id = "service-lifecycle", initialState = "PENDING")
public final class ServiceLifecycleWorkflow {
    private final DeploymentOperations deployments;
    private final InstanceRepository repository;

    public ServiceLifecycleWorkflow(DeploymentOperations deployments, InstanceRepository repository) {
        this.deployments = deployments;
        this.repository = repository;
    }

    @Transition(from = "PENDING", to = "RUNNING", on = "DEPLOY")
    public CompletableFuture<Void> deploy(ServiceContext ctx) {
        return deployments.deploy(ctx.definition()).thenAccept(d -> updateInstance(ctx, "RUNNING"));
    }

    @Transition(from = "RUNNING", to = "STOPPED", on = "STOP")
    public CompletableFuture<Void> stop(ServiceContext ctx) {
        return deployments.scaleToZero(ctx.definition().id()).thenAccept(v -> updateInstance(ctx, "STOPPED"));
    }

    @Transition(from = "STOPPED", to = "RUNNING", on = "START")
    public CompletableFuture<Void> start(ServiceContext ctx) {
        return deployments.deploy(ctx.definition()).thenAccept(d -> updateInstance(ctx, "RUNNING"));
    }

    @Transition(from = "RUNNING", to = "RUNNING", on = "RESTART")
    public CompletableFuture<Void> restart(ServiceContext ctx) {
        return deployments.scaleToZero(ctx.definition().id())
                .thenCompose(v -> deployments.deploy(ctx.definition()))
                .thenAccept(d -> updateInstance(ctx, "RUNNING"));
    }

    private void updateInstance(ServiceContext ctx, String state) {
        String key = KeyConventions.instService(ctx.definition().id());
        repository.find(key).ifPresentOrElse(
                record -> repository.save(record.withState(state), key),
                () -> repository.save(InstanceRecord.create(ctx.definition().id(),
                        com.compute.model.ComputeType.SERVICE, "service-lifecycle", state), key));
    }
}
