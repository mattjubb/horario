package com.compute.model;

import java.util.List;
import java.util.Map;

public record SubtaskRequest(
        String id,
        String workloadClass,
        String jar,
        List<String> args,
        Map<String, String> env
) {
    public SubtaskRequest {
        if (args == null) {
            args = List.of();
        }
        if (env == null) {
            env = Map.of();
        }
    }
}
