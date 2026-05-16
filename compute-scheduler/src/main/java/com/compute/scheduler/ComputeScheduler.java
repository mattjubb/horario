package com.compute.scheduler;

import com.compute.model.ComputeType;

import java.util.concurrent.CompletableFuture;

public interface ComputeScheduler {
    ComputeType type();

    CompletableFuture<Void> start(String id);

    CompletableFuture<Void> stop(String id);

    CompletableFuture<Void> restart(String id);
}
