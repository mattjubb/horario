package com.compute.model;

public record ResourceSpec(String cpu, String memory) {
    public static final ResourceSpec DEFAULT = new ResourceSpec("500m", "512Mi");
}
