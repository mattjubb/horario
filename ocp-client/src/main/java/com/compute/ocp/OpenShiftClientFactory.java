package com.compute.ocp;

import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;

public final class OpenShiftClientFactory {
    private OpenShiftClientFactory() {}

    public static KubernetesClient create() {
        return new KubernetesClientBuilder().build();
    }

    public static String namespace(KubernetesClient client) {
        String ns = System.getenv("COMPUTE_NAMESPACE");
        if (ns != null && !ns.isBlank()) {
            return ns;
        }
        return client.getNamespace() != null ? client.getNamespace() : "default";
    }
}
