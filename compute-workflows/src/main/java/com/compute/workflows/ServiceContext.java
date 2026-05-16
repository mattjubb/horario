package com.compute.workflows;

import com.compute.model.ServiceDefinition;

public record ServiceContext(
        String instanceKey,
        ServiceDefinition definition,
        String namespace
) {}
