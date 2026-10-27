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
import static org.junit.jupiter.api.Assertions.assertThrows;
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
                            null, // SSL bundle
                            null, // API (Ollama)
                            null  // container
                    ))
                    .toList();

            var properties = new DashboardProperties(5, 3, servers);
            var service = new OllamaService(
                    properties,
                    new ObjectMapper(),
                    mock(SslBundles.class),
                    mock(OllamaLibraryLinks.class)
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

    @Test
    void startsOnlyOnePullPerModelButAllowsARetryAfterAFailure() throws Exception {
        var release = new java.util.concurrent.CountDownLatch(1);
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.createContext("/api/pull", exchange -> {
            try {
                release.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            var body = "{\"error\":\"disk full\"}\n".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();

        try {
            var ollama = new DashboardProperties.Server("ollama",
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()), null, null, null, null);
            var service = new OllamaService(new DashboardProperties(5, 3, List.of(ollama)),
                    new ObjectMapper(), mock(SslBundles.class), mock(OllamaLibraryLinks.class));

            service.pull("ollama", "big");
            var duplicate = assertThrows(IllegalStateException.class, () -> service.pull("ollama", "big"));
            assertEquals("big is already being pulled", duplicate.getMessage());

            release.countDown();
            var deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
            while (service.snapshot().getFirst().pulls().getFirst().error() == null) {
                assertTrue(System.nanoTime() < deadline, "pull did not fail in time");
                Thread.sleep(20);
            }
            assertEquals("disk full", service.snapshot().getFirst().pulls().getFirst().error());

            service.pull("ollama", "big");
        } finally {
            release.countDown();
            server.stop(0);
        }
    }

    @Test
    void stopUnloadsTheModelWithKeepAliveZero() throws Exception {
        var received = new java.util.concurrent.atomic.AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/generate", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            var body = "{\"model\":\"qwen:test\",\"done\":true,\"done_reason\":\"unload\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();

        try {
            var ollama = new DashboardProperties.Server("ollama",
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()), null, null, null, null);
            var service = new OllamaService(new DashboardProperties(5, 3, List.of(ollama)),
                    new ObjectMapper(), mock(SslBundles.class), mock(OllamaLibraryLinks.class));

            service.stop("ollama", "qwen:test");

            var request = new ObjectMapper().readTree(received.get());
            assertEquals("qwen:test", request.path("model").asText());
            assertEquals(0, request.path("keep_alive").asInt(-1));
            assertThrows(IllegalArgumentException.class, () -> service.stop("ollama", "../bad"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void loadSendsAGenerateRequestWithOnlyTheModel() throws Exception {
        var received = new java.util.concurrent.atomic.AtomicReference<String>();
        var done = new java.util.concurrent.CountDownLatch(1);
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/generate", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            var body = "{\"model\":\"qwen:test\",\"done\":true,\"done_reason\":\"load\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
            done.countDown();
        });
        server.start();

        try {
            var ollama = new DashboardProperties.Server("ollama",
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()), null, null, null, null);
            var service = new OllamaService(new DashboardProperties(5, 3, List.of(ollama)),
                    new ObjectMapper(), mock(SslBundles.class), mock(OllamaLibraryLinks.class));

            service.load("ollama", "qwen:test");

            assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS));
            var request = new ObjectMapper().readTree(received.get());
            assertEquals("qwen:test", request.path("model").asText());
            assertTrue(request.path("keep_alive").isMissingNode());
            assertThrows(IllegalArgumentException.class, () -> service.load("ollama", "../bad"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void embeddingModelsLoadAndStopThroughEmbed() throws Exception {
        var embeds = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var loaded = new java.util.concurrent.CountDownLatch(1);
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/generate", exchange -> {
            exchange.getRequestBody().readAllBytes();
            var body = "{\"error\":\"\\\"tev1:4b\\\" does not support generate\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(400, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.createContext("/api/embed", exchange -> {
            embeds.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            var body = "{\"model\":\"tev1:4b\",\"embeddings\":[]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
            loaded.countDown();
        });
        server.start();

        try {
            var ollama = new DashboardProperties.Server("ollama",
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()), null, null, null, null);
            var service = new OllamaService(new DashboardProperties(5, 3, List.of(ollama)),
                    new ObjectMapper(), mock(SslBundles.class), mock(OllamaLibraryLinks.class));

            service.load("ollama", "tev1:4b");
            assertTrue(loaded.await(5, java.util.concurrent.TimeUnit.SECONDS));
            var load = new ObjectMapper().readTree(embeds.get(0));
            assertEquals("tev1:4b", load.path("model").asText());
            assertTrue(load.path("input").isMissingNode());

            service.stop("ollama", "tev1:4b");
            assertEquals(0, new ObjectMapper().readTree(embeds.get(1)).path("keep_alive").asInt(-1));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void openAiServersReportStrataTelemetry() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models", exchange -> {
            var body = """
                    {"object": "list", "data": [{"id": "qwen3.8-flash-next-iq3_xxs", "object": "model"}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.createContext("/v1/telemetry", exchange -> {
            var body = """
                    {"schema_version": 1, "instance": {"state": "ready"},
                     "model": {"id": "qwen3.8-flash-next-iq3_xxs", "loaded": true, "context": 131072},
                     "work": {"slots_effective": 4, "active": 1, "queued": 2},
                     "rates": {"answer_tok_s": null, "prefill_tok_s": null},
                     "devices": [{"index": 0, "name": "AMD Radeon", "mem_used": 34060738560,
                                  "mem_total": 34208743424, "util": 3, "temp": 39.0, "power": 17.0}],
                     "ram": {"used": 57481687040, "total": 63850950656},
                     "recent": [{"output_tokens": 108, "decode_ms": 1379.8}],
                     "totals": {"requests": 2, "output_tokens": 109}}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();

        try {
            var strata = new DashboardProperties.Server("strata",
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()), null, null,
                    DashboardProperties.Api.OPENAI, null);
            var service = new OllamaService(new DashboardProperties(5, 3, List.of(strata)),
                    new ObjectMapper(), mock(SslBundles.class), mock(OllamaLibraryLinks.class));

            var status = service.snapshot().getFirst();

            assertEquals(131072, status.models().getFirst().context());
            var telemetry = status.telemetry();
            assertEquals("ready", telemetry.state());
            assertEquals(1, telemetry.active());
            assertEquals(4, telemetry.slots());
            assertEquals(2, telemetry.queued());
            assertEquals("78.3 tok/s", telemetry.getLastSpeedLabel());
            assertEquals("53.53 GiB / 59.47 GiB", telemetry.getRamLabel());
            var gpu = telemetry.devices().getFirst();
            assertEquals("AMD Radeon", gpu.name());
            assertEquals("31.72 GiB / 31.86 GiB", gpu.getMemoryLabel());
            assertEquals(3, gpu.util());
            assertEquals("31.72 GiB", status.getVram());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void openAiServersListTheirModelsFromV1ModelsWithTheToken() throws Exception {
        var authorization = new java.util.concurrent.atomic.AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            var body = """
                    {"object": "list", "data": [{"id": "qwen3.8-flash-next", "object": "model"}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();

        try {
            var strata = new DashboardProperties.Server("strata",
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()), "secret", null,
                    DashboardProperties.Api.OPENAI, null);
            var service = new OllamaService(new DashboardProperties(5, 3, List.of(strata)),
                    new ObjectMapper(), mock(SslBundles.class), mock(OllamaLibraryLinks.class));

            var status = service.snapshot().getFirst();

            assertNull(status.error());
            assertNull(status.availableError());
            assertFalse(status.isOllama());
            assertEquals("Bearer secret", authorization.get());
            assertEquals(List.of("qwen3.8-flash-next"), status.models().stream().map(OllamaService.LoadedModel::name).toList());
            assertEquals("—", status.models().getFirst().getSizeLabel());
            var available = status.available().getFirst();
            assertEquals("qwen3.8-flash-next", available.name());
            assertTrue(available.loaded());
            assertNull(status.telemetry());
            var refused = assertThrows(IllegalArgumentException.class, () -> service.pull("strata", "other"));
            assertEquals("strata is not an Ollama server", refused.getMessage());
        } finally {
            server.stop(0);
        }
    }
}
