package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContainerServiceTest {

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
                    "http://127.0.0.1:" + docker.getAddress().getPort() + "/");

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
            while (service.statuses().get("Strata").busy()) {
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
    void withoutDockerAccessThereAreNoContainers() {
        var service = new ContainerService(dashboard(), new ObjectMapper(), "");

        assertTrue(service.statuses().isEmpty());
        assertThrows(IllegalStateException.class, () -> service.start("Strata"));
    }

    @Test
    void anUnreachableDockerApiIsReportedPerContainer() {
        var service = new ContainerService(dashboard(), new ObjectMapper(), "http://127.0.0.1:9");

        var strata = service.statuses().get("Strata");
        assertEquals("unknown", strata.state());
        assertEquals("Docker API unreachable", strata.error());
    }
}
