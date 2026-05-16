package com.compute.ocp;

import com.compute.model.ComputeType;
import com.compute.model.IdConverter;
import com.compute.model.ResourceSpec;
import com.compute.model.ServiceDefinition;
import io.fabric8.kubernetes.api.model.Container;
import io.fabric8.kubernetes.api.model.apps.Deployment;
import io.fabric8.kubernetes.api.model.apps.DeploymentBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class DeploymentOperations {
    private final KubernetesClient client;
    private final String namespace;

    public DeploymentOperations(KubernetesClient client, String namespace) {
        this.client = client;
        this.namespace = namespace;
    }

    public CompletableFuture<Deployment> deploy(ServiceDefinition def) {
        if (client == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> {
            String name = IdConverter.toKubernetesName(def.id());
            Map<String, String> labels = ResourceLabeler.labels(ComputeType.SERVICE, def.id(), name);
            Container container = RunnerPodSpecBuilder.buildRunnerContainer(
                    def.workloadClass(),
                    def.jar(),
                    List.of(),
                    def.env(),
                    def.resources());

            Deployment deployment = new DeploymentBuilder()
                    .withNewMetadata()
                    .withName(name)
                    .withNamespace(namespace)
                    .withLabels(labels)
                    .endMetadata()
                    .withNewSpec()
                    .withReplicas(def.replicas())
                    .withNewSelector().addToMatchLabels("app", name).endSelector()
                    .withNewTemplate()
                    .withNewMetadata().addToLabels("app", name).addToLabels(labels).endMetadata()
                    .withNewSpec()
                    .addToContainers(container)
                    .addToVolumes(RunnerPodSpecBuilder.workloadVolume())
                    .endSpec()
                    .endTemplate()
                    .endSpec()
                    .build();

            return client.apps().deployments().inNamespace(namespace).resource(deployment).createOrReplace();
        });
    }

    public CompletableFuture<Void> scaleToZero(String pathId) {
        if (client == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(() -> {
            String name = IdConverter.toKubernetesName(pathId);
            Deployment existing = client.apps().deployments().inNamespace(namespace).withName(name).get();
            if (existing != null) {
                existing.getSpec().setReplicas(0);
                client.apps().deployments().inNamespace(namespace).resource(existing).update();
            }
        });
    }

    public CompletableFuture<Void> delete(String pathId) {
        if (client == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(() -> {
            String name = IdConverter.toKubernetesName(pathId);
            client.apps().deployments().inNamespace(namespace).withName(name).delete();
        });
    }

    public int observedReplicas(String pathId) {
        if (client == null) {
            return 0;
        }
        String name = IdConverter.toKubernetesName(pathId);
        Deployment deployment = client.apps().deployments().inNamespace(namespace).withName(name).get();
        if (deployment == null || deployment.getStatus() == null) {
            return 0;
        }
        Integer ready = deployment.getStatus().getReadyReplicas();
        return ready != null ? ready : 0;
    }
}
