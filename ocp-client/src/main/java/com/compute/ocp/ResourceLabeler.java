package com.compute.ocp;

import com.compute.model.ComputeType;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ResourceLabeler {
    public static final String LABEL_TYPE = "compute.type";
    public static final String LABEL_ID = "compute.id";
    public static final String LABEL_INSTANCE = "compute.instance";

    private ResourceLabeler() {}

    public static Map<String, String> labels(ComputeType type, String id, String instanceId) {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put(LABEL_TYPE, type.name().toLowerCase());
        labels.put(LABEL_ID, sanitizeLabel(id));
        if (instanceId != null) {
            labels.put(LABEL_INSTANCE, sanitizeLabel(instanceId));
        }
        labels.put("app.kubernetes.io/managed-by", "compute-orchestrator");
        return labels;
    }

    private static String sanitizeLabel(String value) {
        if (value.length() > 63) {
            return value.substring(0, 63);
        }
        return value;
    }
}
