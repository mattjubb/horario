package com.compute.workflow;

import java.lang.reflect.Method;

public record TransitionDefinition(
        String from,
        String to,
        String event,
        Method method
) {}
