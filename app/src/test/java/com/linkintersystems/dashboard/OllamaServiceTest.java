package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ssl.SslBundles;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class OllamaServiceTest {

    @Test
    void isolatesServerFailuresAndSupportsProxyPrefixes() throws Exception {
        var server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0
        );

        server.createContext("/ollama/api/ps", exchange -> {
            var body = """
                    {
                      "models": [{
                        "name": "qwen:test",
                        "size": 2147483648,
                        "size_vram": 1073741824,
                        "context_length": 131072,
                        "details": {
                          "parameter_size": "32B",
                          "quantization_level": "Q4_K_M"
                        }
                      }]
                    }
                    """.getBytes(StandardCharsets.UTF_8);

            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });

        server.createContext("/ollama/api/tags", exchange -> {
            var body = """
                    {
                      "models": [
                        {"name": "zeta:1b", "size": 1073741824, "details": {"parameter_size": "1B"}},
                        {"name": "qwen:test", "size": 2147483648, "details": {"parameter_size": "32B"}}
                      ]
                    }
                    """.getBytes(StandardCharsets.UTF_8);

            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });

        server.createContext("/broken/api/ps", exchange -> {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });

        server.createContext("/invalid/api/ps", exchange -> {
            var body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });

        server.createContext("/empty/api/ps", exchange -> {
            var body = """
                    {"models":[]}
                    """.getBytes(StandardCharsets.UTF_8);

            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });

        server.start();

        try {
            var base = "http://127.0.0.1:" + server.getAddress().getPort();

            var servers = List.of("ollama", "broken", "invalid", "empty")
                    .stream()
                    .map(name -> new DashboardProperties.Server(
                            name,
                            URI.create(base + "/" + name + "/"),
                            null, // token
                            null  // SSL bundle
                    ))
                    .toList();

            var properties = new DashboardProperties(5, 3, servers);
            var service = new OllamaService(
                    properties,
                    new ObjectMapper(),
                    mock(SslBundles.class)
            );

            var statuses = service.snapshot();

            assertEquals(4, statuses.size());

            var healthy = statuses.get(0);
            assertNull(healthy.error());
            assertEquals(1, healthy.models().size());

            var model = healthy.models().get(0);
            assertEquals("qwen:test", model.name());
            assertEquals("32B", model.parameters());
            assertEquals("Q4_K_M", model.quantization());
            assertEquals(131072L, model.context());
            assertEquals("2.00 GiB", model.getSizeLabel());
            assertEquals("1.00 GiB", model.getVramLabel());
            assertEquals("50%", model.getGpuShare());
            assertEquals("1.00 GiB", healthy.getVram());

            assertNull(healthy.availableError());
            assertEquals(2, healthy.available().size());
            var installed = healthy.available().get(0);
            assertEquals("qwen:test", installed.name());
            assertTrue(installed.loaded());
            assertEquals("2.00 GiB", installed.getSizeLabel());
            assertEquals("zeta:1b", healthy.available().get(1).name());
            assertFalse(healthy.available().get(1).loaded());

            var broken = statuses.get(1);
            assertEquals("Ollama returned HTTP 503", broken.error());
            assertTrue(broken.models().isEmpty());

            var invalid = statuses.get(2);
            assertEquals("Invalid Ollama response", invalid.error());
            assertTrue(invalid.models().isEmpty());

            var empty = statuses.get(3);
            assertNull(empty.error());
            assertTrue(empty.models().isEmpty());
            assertEquals("Ollama returned HTTP 404", empty.availableError());
        } finally {
            server.stop(0);
        }
    }
}