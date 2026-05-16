package com.compute.ocp;

import com.compute.model.ComputeType;
import com.compute.model.IdConverter;
import com.compute.model.JobDefinition;
import com.compute.model.ResourceSpec;
import io.fabric8.kubernetes.api.model.Container;
import io.fabric8.kubernetes.api.model.batch.v1.CronJob;
import io.fabric8.kubernetes.api.model.batch.v1.CronJobBuilder;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class JobOperations {
    private final KubernetesClient client;
    private final String namespace;

    public JobOperations(KubernetesClient client, String namespace) {
        this.client = client;
        this.namespace = namespace;
    }

    public CompletableFuture<CronJob> ensureCronJob(JobDefinition def) {
        if (client == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> {
            if (def.schedule() == null || def.schedule().isBlank()) {
                return null;
            }
            String name = IdConverter.toKubernetesName(def.id()) + "-cron";
            Map<String, String> labels = ResourceLabeler.labels(ComputeType.JOB, def.id(), name);
            Container container = RunnerPodSpecBuilder.buildRunnerContainer(
                    def.workloadClass(),
                    def.jar(),
                    List.of(),
                    def.env(),
                    def.resources());

            CronJob cronJob = new CronJobBuilder()
                    .withNewMetadata()
                    .withName(name)
                    .withNamespace(namespace)
                    .withLabels(labels)
                    .endMetadata()
                    .withNewSpec()
                    .withSchedule(def.schedule())
                    .withNewJobTemplate()
                    .withNewSpec()
                    .withNewTemplate()
                    .withNewSpec()
                    .withRestartPolicy("Never")
                    .addToContainers(container)
                    .addToVolumes(RunnerPodSpecBuilder.workloadVolume())
                    .endSpec()
                    .endTemplate()
                    .endSpec()
                    .endJobTemplate()
                    .endSpec()
                    .build();

            return client.batch().v1().cronjobs().inNamespace(namespace).resource(cronJob).createOrReplace();
        });
    }

    public CompletableFuture<Job> runOnce(JobDefinition def, String runId) {
        if (client == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> {
            String name = IdConverter.toKubernetesName(def.id()) + "-" + runId;
            Map<String, String> labels = ResourceLabeler.labels(ComputeType.JOB, def.id(), runId);
            Container container = RunnerPodSpecBuilder.buildRunnerContainer(
                    def.workloadClass(),
                    def.jar(),
                    List.of(),
                    def.env(),
                    def.resources());

            Job job = new JobBuilder()
                    .withNewMetadata()
                    .withName(name)
                    .withNamespace(namespace)
                    .withLabels(labels)
                    .endMetadata()
                    .withNewSpec()
                    .withTtlSecondsAfterFinished(300)
                    .withNewTemplate()
                    .withNewMetadata().addToLabels(labels).endMetadata()
                    .withNewSpec()
                    .withRestartPolicy("Never")
                    .addToContainers(container)
                    .addToVolumes(RunnerPodSpecBuilder.workloadVolume())
                    .endSpec()
                    .endTemplate()
                    .endSpec()
                    .build();

            return client.batch().v1().jobs().inNamespace(namespace).resource(job).create();
        });
    }

    public CompletableFuture<Job> runSubtask(
            String taskId,
            String subtaskId,
            String workloadClass,
            String jar,
            List<String> args,
            Map<String, String> env,
            ResourceSpec resources) {
        if (client == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> {
            String name = "task-" + taskId + "-" + subtaskId;
            if (name.length() > 63) {
                name = name.substring(0, 63);
            }
            Map<String, String> labels = ResourceLabeler.labels(ComputeType.TASK, taskId, subtaskId);
            Container container = RunnerPodSpecBuilder.buildRunnerContainer(
                    workloadClass, jar, args, env, resources);

            Job job = new JobBuilder()
                    .withNewMetadata()
                    .withName(name)
                    .withNamespace(namespace)
                    .withLabels(labels)
                    .endMetadata()
                    .withNewSpec()
                    .withTtlSecondsAfterFinished(120)
                    .withNewTemplate()
                    .withNewMetadata().addToLabels(labels).endMetadata()
                    .withNewSpec()
                    .withRestartPolicy("Never")
                    .addToContainers(container)
                    .addToVolumes(RunnerPodSpecBuilder.workloadVolume())
                    .endSpec()
                    .endTemplate()
                    .endSpec()
                    .build();

            return client.batch().v1().jobs().inNamespace(namespace).resource(job).create();
        });
    }

    public String jobPhase(String resourceName) {
        Job job = client.batch().v1().jobs().inNamespace(namespace).withName(resourceName).get();
        if (job == null || job.getStatus() == null) {
            return "UNKNOWN";
        }
        if (job.getStatus().getSucceeded() != null && job.getStatus().getSucceeded() > 0) {
            return "SUCCEEDED";
        }
        if (job.getStatus().getFailed() != null && job.getStatus().getFailed() > 0) {
            return "FAILED";
        }
        return "RUNNING";
    }
}
