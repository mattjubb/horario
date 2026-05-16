package com.compute.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ServiceDefinition(
        String id,
        String workloadClass,
        String jar,
        int replicas,
        ResourceSpec resources,
        Map<String, String> env
) {
    public ServiceDefinition {
        if (id == null || !id.startsWith("/")) {
            throw new IllegalArgumentException("Service id must be a path starting with /: " + id);
        }
        if (replicas < 0) {
            throw new IllegalArgumentException("replicas must be >= 0");
        }
        if (resources == null) {
            resources = ResourceSpec.DEFAULT;
        }
        if (env == null) {
            env = Map.of();
        }
    }
}
