package com.compute.workflow;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class WorkflowDefinition {
    private final String id;
    private final Class<?> workflowClass;
    private final String initialState;
    private final Map<String, List<TransitionDefinition>> transitionsByStateAndEvent;

    public WorkflowDefinition(
            String id,
            Class<?> workflowClass,
            String initialState,
            Map<String, List<TransitionDefinition>> transitionsByStateAndEvent) {
        this.id = id;
        this.workflowClass = workflowClass;
        this.initialState = initialState;
        this.transitionsByStateAndEvent = Map.copyOf(transitionsByStateAndEvent);
    }

    public String id() {
        return id;
    }

    public Class<?> workflowClass() {
        return workflowClass;
    }

    public String initialState() {
        return initialState;
    }

    public Optional<TransitionDefinition> findTransition(String currentState, String event) {
        String key = key(currentState, event);
        List<TransitionDefinition> transitions = transitionsByStateAndEvent.get(key);
        if (transitions == null || transitions.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(transitions.getFirst());
    }

    public static String key(String state, String event) {
        return state + "::" + event;
    }
}
