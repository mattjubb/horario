package com.compute.scheduler;

import com.compute.model.ComputeType;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class SchedulerFacade {
    private final Map<ComputeType, ComputeScheduler> schedulers = new EnumMap<>(ComputeType.class);

    public void register(ComputeScheduler scheduler) {
        schedulers.put(scheduler.type(), scheduler);
    }

    public ComputeScheduler get(ComputeType type) {
        ComputeScheduler scheduler = schedulers.get(type);
        if (scheduler == null) {
            throw new IllegalArgumentException("No scheduler for " + type);
        }
        return scheduler;
    }

    public CompletableFuture<Void> start(ComputeType type, String id) {
        return get(type).start(id);
    }

    public CompletableFuture<Void> stop(ComputeType type, String id) {
        return get(type).stop(id);
    }

    public CompletableFuture<Void> restart(ComputeType type, String id) {
        return get(type).restart(id);
    }
}
