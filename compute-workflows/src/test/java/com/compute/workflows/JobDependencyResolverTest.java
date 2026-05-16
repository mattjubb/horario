package com.compute.workflows;

import com.compute.kv.InMemoryKeyValueStore;
import com.compute.model.InstanceRecord;
import com.compute.model.InstanceRepository;
import com.compute.model.JobDefinition;
import com.compute.model.KeyConventions;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JobDependencyResolverTest {

    @Test
    void detectsCycles() {
        JobDependencyResolver resolver = new JobDependencyResolver(
                new InstanceRepository(new InMemoryKeyValueStore()));
        JobDefinition a = new JobDefinition("/a", "c.A", "j", null, List.of("/b"), 60, null, null);
        JobDefinition b = new JobDefinition("/b", "c.B", "j", null, List.of("/a"), 60, null, null);
        assertThrows(IllegalArgumentException.class, () -> resolver.validateAcyclic(List.of(a, b)));
    }

    @Test
    void dependenciesMetWhenSucceeded() {
        InMemoryKeyValueStore store = new InMemoryKeyValueStore();
        InstanceRepository repo = new InstanceRepository(store);
        repo.save(InstanceRecord.create("/dep", com.compute.model.ComputeType.JOB, "wf", "SUCCEEDED"),
                KeyConventions.instJob("/dep"));
        JobDependencyResolver resolver = new JobDependencyResolver(repo);
        JobDefinition job = new JobDefinition("/job", "c.J", "j", null, List.of("/dep"), 60, null, null);
        assertTrue(resolver.dependenciesMet(job));
    }

    @Test
    void dependenciesNotMetWhenMissing() {
        JobDependencyResolver resolver = new JobDependencyResolver(
                new InstanceRepository(new InMemoryKeyValueStore()));
        JobDefinition job = new JobDefinition("/job", "c.J", "j", null, List.of("/dep"), 60, null, null);
        assertFalse(resolver.dependenciesMet(job));
    }
}
