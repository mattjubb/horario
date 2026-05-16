package com.compute.model;

public final class IdConverter {
    private IdConverter() {}

    public static String toKubernetesName(String pathId) {
        String normalized = pathId.startsWith("/") ? pathId.substring(1) : pathId;
        normalized = normalized.replace('/', '-').toLowerCase();
        if (normalized.length() > 63) {
            normalized = normalized.substring(0, 63);
        }
        return normalized.replaceAll("-+", "-").replaceAll("^-|-$", "");
    }
}
