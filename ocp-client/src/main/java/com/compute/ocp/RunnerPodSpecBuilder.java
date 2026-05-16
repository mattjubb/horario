package com.compute.ocp;

import com.compute.model.ResourceSpec;
import io.fabric8.kubernetes.api.model.Container;
import io.fabric8.kubernetes.api.model.ContainerBuilder;
import io.fabric8.kubernetes.api.model.EnvVar;
import io.fabric8.kubernetes.api.model.EnvVarBuilder;
import io.fabric8.kubernetes.api.model.Quantity;
import io.fabric8.kubernetes.api.model.ResourceRequirementsBuilder;
import io.fabric8.kubernetes.api.model.Volume;
import io.fabric8.kubernetes.api.model.VolumeBuilder;
import io.fabric8.kubernetes.api.model.VolumeMount;
import io.fabric8.kubernetes.api.model.VolumeMountBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class RunnerPodSpecBuilder {
    public static final String RUNNER_IMAGE = System.getenv().getOrDefault(
            "COMPUTE_RUNNER_IMAGE", "compute-runner:1.0.0-SNAPSHOT");

    private RunnerPodSpecBuilder() {}

    public static Container buildRunnerContainer(
            String workloadClass,
            String jar,
            List<String> args,
            Map<String, String> env,
            ResourceSpec resources) {
        List<EnvVar> envVars = new ArrayList<>();
        envVars.add(new EnvVarBuilder().withName("WORKLOAD_CLASS").withValue(workloadClass).build());
        envVars.add(new EnvVarBuilder().withName("WORKLOAD_JAR").withValue(jar).build());
        if (args != null && !args.isEmpty()) {
            envVars.add(new EnvVarBuilder().withName("WORKLOAD_ARGS").withValue(String.join(",", args)).build());
        }
        if (env != null) {
            env.forEach((k, v) -> envVars.add(new EnvVarBuilder().withName(k).withValue(v).build()));
        }

        return new ContainerBuilder()
                .withName("runner")
                .withImage(RUNNER_IMAGE)
                .withEnv(envVars)
                .withVolumeMounts(workloadVolumeMount())
                .withResources(new ResourceRequirementsBuilder()
                        .addToRequests("cpu", new Quantity(resources.cpu()))
                        .addToRequests("memory", new Quantity(resources.memory()))
                        .addToLimits("cpu", new Quantity(resources.cpu()))
                        .addToLimits("memory", new Quantity(resources.memory()))
                        .build())
                .build();
    }

    public static Volume workloadVolume() {
        return new VolumeBuilder()
                .withName("workloads")
                .withNewEmptyDir()
                .endEmptyDir()
                .build();
    }

    public static VolumeMount workloadVolumeMount() {
        return new VolumeMountBuilder()
                .withName("workloads")
                .withMountPath("/workloads")
                .build();
    }
}
