package com.compute.runner;

import com.compute.model.Workload;

import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class RunnerMain {
    public static void main(String[] args) throws Exception {
        String workloadClass = requireEnv("WORKLOAD_CLASS");
        String jar = requireEnv("WORKLOAD_JAR");
        List<String> workloadArgs = parseArgs(System.getenv("WORKLOAD_ARGS"));

        Path jarPath = resolveJar(jar);
        try (URLClassLoader loader = new URLClassLoader(
                new URL[]{jarPath.toUri().toURL()},
                RunnerMain.class.getClassLoader())) {
            Class<?> clazz = Class.forName(workloadClass, true, loader);
            if (Workload.class.isAssignableFrom(clazz)) {
                Workload workload = (Workload) clazz.getDeclaredConstructor().newInstance();
                workload.run();
            } else {
                clazz.getMethod("main", String[].class).invoke(null, (Object) workloadArgs.toArray(String[]::new));
            }
        }
        System.out.println("Workload completed: " + workloadClass);
    }

    private static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required env: " + name);
        }
        return value;
    }

    private static List<String> parseArgs(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> args = new ArrayList<>();
        for (String part : raw.split(",")) {
            if (!part.isBlank()) {
                args.add(part.trim());
            }
        }
        return args;
    }

    private static Path resolveJar(String jar) throws Exception {
        if (jar.startsWith("file:")) {
            return Path.of(URI.create(jar));
        }
        if (jar.startsWith("http://") || jar.startsWith("https://")) {
            Path temp = Files.createTempFile("workload-", ".jar");
            try (InputStream in = URI.create(jar).toURL().openStream()) {
                Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
            }
            return temp;
        }
        Path local = Path.of(jar);
        if (Files.exists(local)) {
            return local;
        }
        Path mounted = Path.of("/workloads", jar);
        if (Files.exists(mounted)) {
            return mounted;
        }
        throw new IllegalArgumentException("Cannot resolve JAR: " + jar);
    }
}
