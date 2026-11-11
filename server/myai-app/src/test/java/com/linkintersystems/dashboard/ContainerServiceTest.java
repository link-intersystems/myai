package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContainerServiceTest {

    @TempDir
    Path dataDir;

    private static final ContainerProperties MODELS = new ContainerProperties(List.of(
            new ContainerProperties.Model("qwen", "IQ3_S", "Qwen IQ3_S"),
            new ContainerProperties.Model("coder", "IQ1_M", "Coder")), 3, List.of("main", "helper"));

    private static DashboardProperties dashboard() {
        return new DashboardProperties(5, 3, List.of(
                new DashboardProperties.Server("AI Main", URI.create("http://main:11434"), null, null, null, null),
                new DashboardProperties.Server("Strata", URI.create("http://strata:8080"), null, null,
                        DashboardProperties.Api.OPENAI, "myai-strata-1")));
    }

    @Test
    void reportsStartsAndStopsTheServersContainerThroughTheDockerApi() throws Exception {
        var calls = new CopyOnWriteArrayList<String>();
        var docker = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        docker.createContext("/containers/myai-strata-1/", exchange -> {
            calls.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            if (exchange.getRequestURI().getPath().endsWith("/json")) {
                var body = "{\"Name\": \"/myai-strata-1\", \"State\": {\"Status\": \"exited\"}}"
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(body);
                }
            } else {
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
            }
        });
        docker.start();

        try {
            var service = new ContainerService(dashboard(), MODELS, new ObjectMapper(),
                    "http://127.0.0.1:" + docker.getAddress().getPort() + "/", dataDir);

            var statuses = service.statuses();
            assertEquals(1, statuses.size());
            var strata = statuses.get("Strata");
            assertEquals("myai-strata-1", strata.name());
            assertEquals("exited", strata.state());
            assertFalse(strata.isRunning());

            service.start("Strata");
            assertTrue(calls.contains("POST /containers/myai-strata-1/start"));

            service.stop("Strata");
            var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (service.statuses().get("Strata").isBusy()) {
                assertTrue(System.nanoTime() < deadline, "stop did not finish in time");
                Thread.sleep(20);
            }
            assertTrue(calls.contains("POST /containers/myai-strata-1/stop"));

            var refused = assertThrows(IllegalArgumentException.class, () -> service.start("AI Main"));
            assertEquals("AI Main has no container", refused.getMessage());
        } finally {
            docker.stop(0);
        }
    }

    @Test
    void savesTheSettingsAndRestartsTheContainerWhenItRuns() throws Exception {
        var calls = new CopyOnWriteArrayList<String>();
        var docker = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        docker.createContext("/containers/myai-strata-1/", exchange -> {
            calls.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            if (exchange.getRequestURI().getPath().endsWith("/json")) {
                var body = "{\"State\": {\"Status\": \"running\"}}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(body);
                }
            } else {
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
            }
        });
        docker.start();

        try {
            var service = new ContainerService(dashboard(), MODELS, new ObjectMapper(),
                    "http://127.0.0.1:" + docker.getAddress().getPort(), dataDir);
            assertTrue(service.statuses().get("Strata").context().isEmpty());

            assertTrue(service.configure("Strata", 131072, "2=helper,0=helper,1=main", "coder/IQ1_M"));
            assertEquals("131072", Files.readString(dataDir.resolve("containers/myai-strata-1.context")).strip());
            assertEquals("0=helper,1=main,2=helper",
                    Files.readString(dataDir.resolve("containers/myai-strata-1.gpu-roles")).strip());
            assertEquals("coder", Files.readString(dataDir.resolve("containers/myai-strata-1.family")).strip());
            assertEquals("IQ1_M", Files.readString(dataDir.resolve("containers/myai-strata-1.model")).strip());
            var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (service.statuses().get("Strata").isBusy()) {
                assertTrue(System.nanoTime() < deadline, "restart did not finish in time");
                Thread.sleep(20);
            }
            assertTrue(calls.contains("POST /containers/myai-strata-1/restart"));
            assertEquals(131072, service.statuses().get("Strata").context().getAsInt());
            var configured = service.statuses().get("Strata");
            assertEquals("0=helper,1=main,2=helper", configured.gpuRoles());
            assertEquals("main", configured.roleOf(1));
            assertEquals("coder/IQ1_M", service.statuses().get("Strata").model());

            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", 512, null, null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, "0,1", null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, "1=main,1=helper", null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, "3=helper", null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, "0=boss", null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, "0=main,", null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, "0=helper,1=helper", null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, "0=main,1=main", null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, null, null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("AI Main", 131072, null, null));
            assertThrows(IllegalArgumentException.class, () -> service.configure("Strata", null, null, "qwen/IQ9"));
        } finally {
            docker.stop(0);
        }
    }

    @Test
    void aStoppedContainerKeepsTheSettingsForItsNextStart() throws Exception {
        var docker = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        docker.createContext("/containers/myai-strata-1/", exchange -> {
            var body = "{\"State\": {\"Status\": \"exited\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        docker.start();

        try {
            var service = new ContainerService(dashboard(), MODELS, new ObjectMapper(),
                    "http://127.0.0.1:" + docker.getAddress().getPort(), dataDir);

            assertFalse(service.configure("Strata", 65536, null, null));
            assertFalse(service.configure("Strata", null, "1=main", null));
            var strata = service.statuses().get("Strata");
            assertEquals(65536, strata.context().getAsInt());
            assertEquals("1=main", strata.gpuRoles());
            assertEquals("off", strata.roleOf(0));
        } finally {
            docker.stop(0);
        }
    }

    @Test
    void followsTheMultiplexedLogLineByLine() throws Exception {
        var query = new java.util.concurrent.atomic.AtomicReference<String>();
        var docker = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        docker.createContext("/containers/myai-strata-1/logs", exchange -> {
            query.set(exchange.getRequestURI().getQuery());
            var log = new java.io.ByteArrayOutputStream();
            // A line split across two frames, a progress line redrawn with \r and colored text.
            frame(log, 1, "2026-10-27T12:00:00.000000001Z Starting Strata: IQ3_S\n2026-10-27T12:00:01.5Z Load");
            frame(log, 2, "ing 10%\rLoading 100%\n2026-10-27T12:00:02Z \u001B[32mServing\u001B[0m\n");
            exchange.sendResponseHeaders(200, log.size());
            try (var output = exchange.getResponseBody()) {
                log.writeTo(output);
            }
        });
        docker.start();

        try {
            var service = new ContainerService(dashboard(), MODELS, new ObjectMapper(),
                    "http://127.0.0.1:" + docker.getAddress().getPort(), dataDir);
            var lines = new java.util.ArrayList<String>();

            service.followLogs("Strata", null, 300, (time, text) -> lines.add(time + " " + text));
            assertTrue(query.get().contains("follow=1") && query.get().contains("tail=300"), query.get());
            assertEquals(List.of("2026-10-27T12:00:00.000000001Z Starting Strata: IQ3_S",
                    "2026-10-27T12:00:01.500Z Loading 100%", "2026-10-27T12:00:02Z Serving"), lines);

            service.followLogs("Strata", java.time.Instant.parse("2026-10-27T12:00:02Z"), 300, (time, text) -> { });
            assertTrue(query.get().contains("since=1793102402.000000001"), query.get());
        } finally {
            docker.stop(0);
        }
    }

    private static void frame(java.io.ByteArrayOutputStream log, int stream, String text) {
        var payload = text.getBytes(StandardCharsets.UTF_8);
        log.writeBytes(java.nio.ByteBuffer.allocate(8).put((byte) stream).putInt(4, payload.length).array());
        log.writeBytes(payload);
    }

    @Test
    void withoutDockerAccessThereAreNoContainers() {
        var service = new ContainerService(dashboard(), MODELS, new ObjectMapper(), "", dataDir);

        assertTrue(service.statuses().isEmpty());
        assertThrows(IllegalStateException.class, () -> service.start("Strata"));
    }

    @Test
    void anUnreachableDockerApiIsReportedPerContainer() {
        var service = new ContainerService(dashboard(), MODELS, new ObjectMapper(), "http://127.0.0.1:9", dataDir);

        var strata = service.statuses().get("Strata");
        assertEquals("unknown", strata.state());
        assertEquals("Docker API unreachable", strata.error());
    }
}
