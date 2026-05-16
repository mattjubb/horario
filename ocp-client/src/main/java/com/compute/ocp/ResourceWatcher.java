package com.compute.ocp;

import com.compute.kv.KeyValueStore;
import com.compute.model.ComputeType;
import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.KeyConventions;
import io.fabric8.kubernetes.api.model.apps.Deployment;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.informers.ResourceEventHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ResourceWatcher {
    private static final Logger log = LoggerFactory.getLogger(ResourceWatcher.class);

    private final KubernetesClient client;
    private final String namespace;
    private final InstanceRepository repository;

    public ResourceWatcher(KubernetesClient client, String namespace, KeyValueStore store) {
        this.client = client;
        this.namespace = namespace;
        this.repository = new InstanceRepository(store);
    }

    public void start() {
        client.apps().deployments().inNamespace(namespace).inform(new ResourceEventHandler<>() {
            @Override
            public void onAdd(Deployment deployment) {
                syncDeployment(deployment);
            }

            @Override
            public void onUpdate(Deployment old, Deployment current) {
                syncDeployment(current);
            }

            @Override
            public void onDelete(Deployment deployment, boolean deleted) {
                syncDeployment(deployment);
            }
        });
        log.info("Started deployment informer in namespace {}", namespace);
    }

    private void syncDeployment(Deployment deployment) {
        String computeId = deployment.getMetadata().getLabels().get(ResourceLabeler.LABEL_ID);
        if (computeId == null) {
            return;
        }
        String key = KeyConventions.instService(computeId);
        repository.find(key).ifPresent(record -> {
            int ready = deployment.getStatus() != null && deployment.getStatus().getReadyReplicas() != null
                    ? deployment.getStatus().getReadyReplicas() : 0;
            int desired = deployment.getSpec() != null && deployment.getSpec().getReplicas() != null
                    ? deployment.getSpec().getReplicas() : 0;
            InstanceRecord updated = record.withReplicas(ready, desired);
            repository.save(updated, key);
            log.debug("Synced deployment {} replicas {}/{}", computeId, ready, desired);
        });
    }
}
