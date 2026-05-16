package com.compute.model;

public final class KeyConventions {
    private KeyConventions() {}

    public static String defService(String id) {
        return "def:service:" + id;
    }

    public static String defJob(String id) {
        return "def:job:" + id;
    }

    public static String instService(String id) {
        return "inst:service:" + id;
    }

    public static String instJob(String id) {
        return "inst:job:" + id;
    }

    public static String instJobRun(String jobId, String runId) {
        return "inst:job-run:" + jobId + ":" + runId;
    }

    public static String instTask(String taskId) {
        return "inst:task:" + taskId;
    }

    public static String instSubtask(String taskId, String subtaskId) {
        return "inst:subtask:" + taskId + ":" + subtaskId;
    }

    public static String prefixInstances(ComputeType type) {
        return switch (type) {
            case SERVICE -> "inst:service:";
            case JOB -> "inst:job:";
            case TASK -> "inst:task:";
        };
    }
}
