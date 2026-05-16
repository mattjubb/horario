package com.compute.controlplane;

import com.compute.model.ComputeType;
import com.compute.model.InstanceRecord;
import com.compute.model.JsonMapper;
import com.compute.model.KeyConventions;
import com.compute.model.TaskRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HttpRouter {
    private static final ObjectMapper JSON = JsonMapper.get();
    private static final Pattern SERVICE_ACTION =
            Pattern.compile("^/api/v1/services/(.+)/(start|stop|restart)$");
    private static final Pattern JOB_ACTION =
            Pattern.compile("^/api/v1/jobs/(.+)/(start|stop|restart|trigger)$");

    private final ComputeBootstrap bootstrap;
    private HttpServer server;

    public HttpRouter(ComputeBootstrap bootstrap) {
        this.bootstrap = bootstrap;
    }

    public void start(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", this::handle);
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        addCors(exchange);
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();

            if ("GET".equals(method) && "/api/v1/services".equals(path)) {
                writeJson(exchange, 200, bootstrap.instanceRepository().listByType(ComputeType.SERVICE));
                return;
            }
            if ("GET".equals(method) && "/api/v1/jobs".equals(path)) {
                writeJson(exchange, 200, bootstrap.instanceRepository().listByType(ComputeType.JOB));
                return;
            }
            if ("GET".equals(method) && "/api/v1/tasks".equals(path)) {
                writeJson(exchange, 200, bootstrap.instanceRepository().listByType(ComputeType.TASK));
                return;
            }
            if ("GET".equals(method) && path.startsWith("/api/v1/definitions/services")) {
                writeJson(exchange, 200, bootstrap.store().listKeys("def:service:"));
                return;
            }
            if ("GET".equals(method) && path.startsWith("/api/v1/definitions/jobs")) {
                writeJson(exchange, 200, bootstrap.store().listKeys("def:job:"));
                return;
            }
            if ("POST".equals(method) && "/api/v1/tasks".equals(path)) {
                TaskRequest request = JSON.readValue(readBody(exchange), TaskRequest.class);
                String taskId = bootstrap.taskScheduler().submit(request).join();
                writeJson(exchange, 202, Map.of("taskId", taskId));
                return;
            }

            Matcher serviceMatcher = SERVICE_ACTION.matcher(path);
            if ("POST".equals(method) && serviceMatcher.matches()) {
                String id = "/" + URLDecoder.decode(serviceMatcher.group(1), StandardCharsets.UTF_8);
                String action = serviceMatcher.group(2);
                runAction(ComputeType.SERVICE, id, action);
                writeJson(exchange, 202, Map.of("id", id, "action", action));
                return;
            }

            Matcher jobMatcher = JOB_ACTION.matcher(path);
            if ("POST".equals(method) && jobMatcher.matches()) {
                String id = "/" + URLDecoder.decode(jobMatcher.group(1), StandardCharsets.UTF_8);
                String action = jobMatcher.group(2);
                if ("trigger".equals(action) || "start".equals(action) || "restart".equals(action)) {
                    bootstrap.schedulerFacade().start(ComputeType.JOB, id).join();
                } else if ("stop".equals(action)) {
                    bootstrap.schedulerFacade().stop(ComputeType.JOB, id).join();
                }
                writeJson(exchange, 202, Map.of("id", id, "action", action));
                return;
            }

            if ("GET".equals(method) && !path.startsWith("/api/")) {
                serveStatic(exchange, path);
                return;
            }

            writeJson(exchange, 404, Map.of("error", "Not found", "path", path));
        } catch (Exception e) {
            writeJson(exchange, 500, Map.of("error", e.getMessage()));
        }
    }

    private void runAction(ComputeType type, String id, String action) {
        switch (action) {
            case "start" -> bootstrap.schedulerFacade().start(type, id).join();
            case "stop" -> bootstrap.schedulerFacade().stop(type, id).join();
            case "restart" -> bootstrap.schedulerFacade().restart(type, id).join();
            default -> throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    private void serveStatic(HttpExchange exchange, String path) throws IOException {
        String resource = path.equals("/") ? "/index.html" : path;
        InputStream stream = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream("static" + resource);
        if (stream == null) {
            writeJson(exchange, 404, Map.of("error", "Not found"));
            return;
        }
        String contentType = resource.endsWith(".css") ? "text/css"
                : resource.endsWith(".js") ? "application/javascript" : "text/html";
        byte[] bytes = stream.readAllBytes();
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void addCors(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
    }

    private static byte[] readBody(HttpExchange exchange) throws IOException {
        return exchange.getRequestBody().readAllBytes();
    }

    private static void writeJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
