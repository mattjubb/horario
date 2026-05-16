package com.compute.scheduler;

import com.compute.kv.KeyValueStore;
import com.compute.model.JobDefinition;
import com.compute.model.JsonMapper;
import com.compute.model.KeyConventions;
import com.compute.model.ServiceDefinition;
import com.compute.workflows.JobDependencyResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class DefinitionLoader {
    private final KeyValueStore store;
    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory())
            .findAndRegisterModules();

    public DefinitionLoader(KeyValueStore store) {
        this.store = store;
    }

    public List<ServiceDefinition> loadServices(Path root) throws IOException {
        if (!Files.exists(root)) {
            return List.of();
        }
        List<ServiceDefinition> definitions = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        try (Stream<Path> paths = Files.walk(root)) {
            paths.filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".yml"))
                    .forEach(p -> {
                        try {
                            ServiceDefinition def = yamlMapper.readValue(p.toFile(), ServiceDefinition.class);
                            ServiceDefinition withId = ensureServiceId(def, root, p);
                            if (!ids.add(withId.id())) {
                                throw new IllegalArgumentException("Duplicate service id: " + withId.id());
                            }
                            definitions.add(withId);
                            store.put(KeyConventions.defService(withId.id()),
                                    JsonMapper.get().writeValueAsBytes(withId));
                        } catch (IOException e) {
                            throw new IllegalStateException("Failed to load " + p, e);
                        }
                    });
        }
        return definitions;
    }

    public List<JobDefinition> loadJobs(Path root) throws IOException {
        if (!Files.exists(root)) {
            return List.of();
        }
        List<JobDefinition> definitions = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        try (Stream<Path> paths = Files.walk(root)) {
            paths.filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".yml"))
                    .forEach(p -> {
                        try {
                            JobDefinition def = yamlMapper.readValue(p.toFile(), JobDefinition.class);
                            JobDefinition withId = ensureJobId(def, root, p);
                            if (!ids.add(withId.id())) {
                                throw new IllegalArgumentException("Duplicate job id: " + withId.id());
                            }
                            definitions.add(withId);
                            store.put(KeyConventions.defJob(withId.id()),
                                    JsonMapper.get().writeValueAsBytes(withId));
                        } catch (IOException e) {
                            throw new IllegalStateException("Failed to load " + p, e);
                        }
                    });
        }
        new JobDependencyResolver(new com.compute.model.InstanceRepository(store)).validateAcyclic(definitions);
        return definitions;
    }

    public ServiceDefinition getService(String id) {
        return store.get(KeyConventions.defService(id))
                .map(bytes -> {
                    try {
                        return JsonMapper.get().readValue(bytes, ServiceDefinition.class);
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .orElseThrow(() -> new IllegalArgumentException("Unknown service: " + id));
    }

    public JobDefinition getJob(String id) {
        return store.get(KeyConventions.defJob(id))
                .map(bytes -> {
                    try {
                        return JsonMapper.get().readValue(bytes, JobDefinition.class);
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .orElseThrow(() -> new IllegalArgumentException("Unknown job: " + id));
    }

    private static ServiceDefinition ensureServiceId(ServiceDefinition def, Path root, Path file) {
        if (def.id() != null && !def.id().isBlank()) {
            return def;
        }
        String relative = root.relativize(file.getParent()).toString().replace('\\', '/');
        String id = "/" + relative;
        return new ServiceDefinition(id, def.workloadClass(), def.jar(), def.replicas(),
                def.resources(), def.env());
    }

    private static JobDefinition ensureJobId(JobDefinition def, Path root, Path file) {
        if (def.id() != null && !def.id().isBlank()) {
            return def;
        }
        String relative = root.relativize(file.getParent()).toString().replace('\\', '/');
        String id = "/" + relative;
        return new JobDefinition(id, def.workloadClass(), def.jar(), def.schedule(),
                def.dependsOn(), def.timeoutSeconds(), def.resources(), def.env());
    }
}
