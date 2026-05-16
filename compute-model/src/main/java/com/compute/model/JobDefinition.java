package com.compute.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record JobDefinition(
        String id,
        String workloadClass,
        String jar,
        String schedule,
        List<String> dependsOn,
        long timeoutSeconds,
        ResourceSpec resources,
        Map<String, String> env
) {
    public JobDefinition {
        if (id == null || !id.startsWith("/")) {
            throw new IllegalArgumentException("Job id must be a path starting with /: " + id);
        }
        if (dependsOn == null) {
            dependsOn = List.of();
        }
        if (resources == null) {
            resources = ResourceSpec.DEFAULT;
        }
        if (env == null) {
            env = Map.of();
        }
        if (timeoutSeconds <= 0) {
            timeoutSeconds = 3600;
        }
    }
}
