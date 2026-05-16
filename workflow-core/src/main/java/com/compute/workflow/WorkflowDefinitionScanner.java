package com.compute.workflow;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WorkflowDefinitionScanner {

    public WorkflowDefinition scan(Class<?> workflowClass) {
        Workflow workflow = workflowClass.getAnnotation(Workflow.class);
        if (workflow == null) {
            throw new IllegalArgumentException("Missing @Workflow on " + workflowClass.getName());
        }

        String initialState = workflow.initialState();
        if (initialState.isBlank()) {
            initialState = inferInitialState(workflowClass);
        }

        Map<String, List<TransitionDefinition>> transitions = new HashMap<>();
        for (Method method : workflowClass.getDeclaredMethods()) {
            Transition transition = method.getAnnotation(Transition.class);
            if (transition == null) {
                continue;
            }
            validateTransitionMethod(method);
            method.setAccessible(true);
            TransitionDefinition definition = new TransitionDefinition(
                    transition.from(),
                    transition.to(),
                    transition.on(),
                    method);
            transitions
                    .computeIfAbsent(WorkflowDefinition.key(transition.from(), transition.on()), k -> new ArrayList<>())
                    .add(definition);
        }

        if (transitions.isEmpty()) {
            throw new IllegalArgumentException("No @Transition methods on " + workflowClass.getName());
        }

        return new WorkflowDefinition(workflow.id(), workflowClass, initialState, transitions);
    }

    private static String inferInitialState(Class<?> workflowClass) {
        for (Method method : workflowClass.getDeclaredMethods()) {
            Transition transition = method.getAnnotation(Transition.class);
            if (transition != null) {
                return transition.from();
            }
        }
        throw new IllegalArgumentException("Cannot infer initial state for " + workflowClass.getName());
    }

    private static void validateTransitionMethod(Method method) {
        if (!Modifier.isPublic(method.getModifiers())) {
            throw new IllegalArgumentException("@Transition method must be public: " + method);
        }
        Class<?> returnType = method.getReturnType();
        if (!java.util.concurrent.CompletableFuture.class.isAssignableFrom(returnType)) {
            throw new IllegalArgumentException("@Transition must return CompletableFuture: " + method);
        }
        if (method.getParameterCount() != 1) {
            throw new IllegalArgumentException("@Transition must have exactly one context parameter: " + method);
        }
    }
}
