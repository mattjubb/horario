package com.compute.controlplane;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public final class ControlPlaneMain {
    private static final Logger log = LoggerFactory.getLogger(ControlPlaneMain.class);

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("COMPUTE_HTTP_PORT", "8080"));
        Path definitions = Path.of(System.getenv().getOrDefault(
                "COMPUTE_DEFINITIONS_DIR", "compute-orchestrator/deploy/definitions"));
        if (!definitions.toFile().exists()) {
            definitions = Path.of("deploy/definitions");
        }

        ComputeBootstrap bootstrap = new ComputeBootstrap(definitions);
        HttpRouter router = new HttpRouter(bootstrap);
        router.start(port);
        log.info("Compute control plane listening on port {}", port);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            router.stop();
            bootstrap.shutdown();
        }));

        Thread.currentThread().join();
    }
}
