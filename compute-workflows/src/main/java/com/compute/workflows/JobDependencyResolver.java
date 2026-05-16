package com.compute.workflows;

import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.JobDefinition;
import com.compute.model.KeyConventions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class JobDependencyResolver {
    private final InstanceRepository repository;

    public JobDependencyResolver(InstanceRepository repository) {
        this.repository = repository;
    }

    public boolean dependenciesMet(JobDefinition definition) {
        for (String dep : definition.dependsOn()) {
            String key = KeyConventions.instJob(dep);
            InstanceRecord record = repository.find(key).orElse(null);
            if (record == null || !"SUCCEEDED".equals(record.state())) {
                return false;
            }
        }
        return true;
    }

    public void validateAcyclic(List<JobDefinition> definitions) {
        Map<String, List<String>> graph = new HashMap<>();
        for (JobDefinition def : definitions) {
            graph.put(def.id(), new ArrayList<>(def.dependsOn()));
        }
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (String id : graph.keySet()) {
            if (hasCycle(id, graph, visiting, visited)) {
                throw new IllegalArgumentException("Cyclic job dependencies detected involving " + id);
            }
        }
    }

    private boolean hasCycle(String node, Map<String, List<String>> graph, Set<String> visiting, Set<String> visited) {
        if (visited.contains(node)) {
            return false;
        }
        if (!visiting.add(node)) {
            return true;
        }
        for (String dep : graph.getOrDefault(node, List.of())) {
            if (hasCycle(dep, graph, visiting, visited)) {
                return true;
            }
        }
        visiting.remove(node);
        visited.add(node);
        return false;
    }

    public List<JobDefinition> topologicalSort(List<JobDefinition> definitions) {
        validateAcyclic(definitions);
        Map<String, JobDefinition> byId = new HashMap<>();
        for (JobDefinition d : definitions) {
            byId.put(d.id(), d);
        }
        List<JobDefinition> sorted = new ArrayList<>();
        Set<String> done = new HashSet<>();
        while (sorted.size() < definitions.size()) {
            boolean progress = false;
            for (JobDefinition def : definitions) {
                if (done.contains(def.id())) {
                    continue;
                }
                boolean ready = def.dependsOn().stream().allMatch(done::contains);
                if (ready) {
                    sorted.add(def);
                    done.add(def.id());
                    progress = true;
                }
            }
            if (!progress) {
                throw new IllegalStateException("Failed to sort job definitions");
            }
        }
        return sorted;
    }
}
