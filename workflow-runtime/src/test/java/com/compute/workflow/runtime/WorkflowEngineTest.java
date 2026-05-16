package com.compute.workflow.runtime;

import com.compute.kv.InMemoryKeyValueStore;
import com.compute.workflow.Transition;
import com.compute.workflow.Workflow;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowEngineTest {

    @Workflow(id = "test", initialState = "A")
    public static class TestWorkflow {
        final AtomicBoolean ran = new AtomicBoolean();

        @Transition(from = "A", to = "B", on = "GO")
        public CompletableFuture<Void> go(String ctx) {
            ran.set(true);
            return CompletableFuture.completedFuture(null);
        }
    }

    @Test
    void transitionsAsync() {
        InMemoryKeyValueStore store = new InMemoryKeyValueStore();
        WorkflowEngine engine = new WorkflowEngine(new KvWorkflowInstanceStore(store));
        TestWorkflow host = new TestWorkflow();
        engine.register(TestWorkflow.class, host);
        engine.getOrCreateInstance("i1", "test", "ctx", String.class);
        engine.sendEvent("i1", "GO", String.class).join();
        assertTrue(host.ran.get());
        WorkflowInstance<String> instance = engine.getOrCreateInstance("i1", "test", "ctx", String.class);
        assertEquals("B", instance.currentState());
    }
}
