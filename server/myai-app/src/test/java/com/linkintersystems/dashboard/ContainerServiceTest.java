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
            var service = new ContainerService(dashboard(), new ObjectMapper(),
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
    void savesTheContextAndRestartsTheContainerWhenItRuns() throws Exception {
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
            var service = new ContainerService(dashboard(), new ObjectMapper(),
                    "http://127.0.0.1:" + docker.getAddress().getPort(), dataDir);
            assertTrue(service.statuses().get("Strata").context().isEmpty());

            assertTrue(service.setContext("Strata", 131072));
            assertEquals("131072", Files.readString(dataDir.resolve("containers/myai-strata-1.context")).strip());
            var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (service.statuses().get("Strata").isBusy()) {
                assertTrue(System.nanoTime() < deadline, "restart did not finish in time");
                Thread.sleep(20);
            }
            assertTrue(calls.contains("POST /containers/myai-strata-1/restart"));
            assertEquals(131072, service.statuses().get("Strata").context().getAsInt());

            assertThrows(IllegalArgumentException.class, () -> service.setContext("Strata", 512));
            assertThrows(IllegalArgumentException.class, () -> service.setContext("AI Main", 131072));
        } finally {
            docker.stop(0);
        }
    }

    @Test
    void aStoppedContainerKeepsTheContextForItsNextStart() throws Exception {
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
            var service = new ContainerService(dashboard(), new ObjectMapper(),
                    "http://127.0.0.1:" + docker.getAddress().getPort(), dataDir);

            assertFalse(service.setContext("Strata", 65536));
            assertEquals(65536, service.statuses().get("Strata").context().getAsInt());
        } finally {
            docker.stop(0);
        }
    }

    @Test
    void withoutDockerAccessThereAreNoContainers() {
        var service = new ContainerService(dashboard(), new ObjectMapper(), "", dataDir);

        assertTrue(service.statuses().isEmpty());
        assertThrows(IllegalStateException.class, () -> service.start("Strata"));
    }

    @Test
    void anUnreachableDockerApiIsReportedPerContainer() {
        var service = new ContainerService(dashboard(), new ObjectMapper(), "http://127.0.0.1:9", dataDir);

        var strata = service.statuses().get("Strata");
        assertEquals("unknown", strata.state());
        assertEquals("Docker API unreachable", strata.error());
    }
}
