package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class OllamaServiceTest {
    @Test
    void isolatesServerFailuresAndSupportsProxyPrefixes() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ollama/api/ps", exchange -> {
            var body = """
                {"models":[{"name":"qwen:test","size":2147483648,"size_vram":1073741824,
                "context_length":131072,"details":{"parameter_size":"32B","quantization_level":"Q4_K_M"}}]}
                """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.createContext("/broken/api/ps", exchange -> {
            exchange.sendResponseHeaders(503, -1); exchange.close();
        });
        server.createContext("/invalid/api/ps", exchange -> {
            var body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.createContext("/empty/api/ps", exchange -> {
            var body = "{\"models\":[]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        try {
            var base = "http://127.0.0.1:" + server.getAddress().getPort();
            var properties = new DashboardProperties(5, 3,
                List.of("ollama", "broken", "invalid", "empty").stream()
                    .map(name -> new DashboardProperties.Server(name, URI.create(base + "/" + name + "/")))
                    .toList());
            var statuses = new OllamaService(properties, new ObjectMapper()).snapshot();
            assertNull(statuses.get(0).error());
            var model = statuses.get(0).models().get(0);
            assertEquals("qwen:test", model.name());
            assertEquals("50%", model.getGpuShare());
            assertEquals(131072L, model.context());
            assertEquals("1.00 GiB", statuses.get(0).getVram());
            assertEquals("Ollama returned HTTP 503", statuses.get(1).error());
            assertEquals("Invalid Ollama response", statuses.get(2).error());
            assertTrue(statuses.get(3).models().isEmpty());
            assertNull(statuses.get(3).error());
        } finally { server.stop(0); }
    }
}
