package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class OllamaService {
    private final DashboardProperties properties;
    private final ObjectMapper mapper;
    private final OllamaLibraryLinks links;
    private final Map<DashboardProperties.Server, HttpClient> clients;
    private final Map<String, Map<String, PullStatus>> pulls = new ConcurrentHashMap<>();
    private final Map<String, Map<String, LoadStatus>> loads = new ConcurrentHashMap<>();
    private static final Pattern MODEL_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:/-]{0,199}");
    // Ollama's answer to a generate request for an embedding model; those load and unload through /api/embed.
    private static final String NO_GENERATE = "does not support generate";
    private static final Duration FAILED_PULL_RETENTION = Duration.ofMinutes(10);

    public OllamaService(DashboardProperties properties, ObjectMapper mapper, SslBundles sslBundles,
                         OllamaLibraryLinks links) {
        this.properties = properties;
        this.mapper = mapper;
        this.links = links;
        this.clients = properties.servers().stream()
                .collect(Collectors.toMap(
                        server -> server,
                        server -> {
                            var builder = HttpClient.newBuilder()
                                    .connectTimeout(
                                            Duration.ofSeconds(properties.timeoutSeconds()));

                            if (server.sslBundle() != null
                                    && !server.sslBundle().isBlank()) {
                                builder.sslContext(
                                        sslBundles.getBundle(server.sslBundle())
                                                .createSslContext());
                            }

                            return builder.build();
                        },
                        (existing, duplicate) -> existing
                ));
    }

    public List<ServerStatus> snapshot() {
        var requests = properties.servers().stream().map(this::fetch).toList();
        CompletableFuture.allOf(requests.toArray(CompletableFuture[]::new)).join();
        return requests.stream().map(CompletableFuture::join).toList();
    }

    /**
     * Starts pulling a model in the background; progress is reported through {@link ServerStatus#pulls()}.
     */
    public void pull(String serverName, String model) {
        var server = ollamaServer(serverName);
        requireModelName(model);
        var serverPulls = pulls.computeIfAbsent(server.name(), name -> new ConcurrentHashMap<>());
        // Atomic, so that two requests cannot both start the same pull; a failed pull may be retried.
        serverPulls.compute(model, (key, pull) -> {
            if (pull != null && pull.error() == null) {
                throw new IllegalStateException(model + " is already being pulled");
            }
            return PullStatus.started(model);
        });

        // No request timeout: downloads of large models can take a long time. The response is streamed
        // as one JSON object per line, so it is consumed on its own virtual thread.
        var request = request(server, "/api/pull")
                .POST(HttpRequest.BodyPublishers.ofString(json(Map.of("model", model, "stream", true))))
                .header("Content-Type", "application/json")
                .build();
        var client = clients.get(server);
        Thread.ofVirtual().name("pull-" + model).start(() -> {
            String error;
            try {
                error = streamPull(client.send(request, HttpResponse.BodyHandlers.ofLines()), serverPulls, model);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                error = "Pull interrupted";
            } catch (Exception e) {
                error = "Connection failed";
            }
            if (error == null) {
                serverPulls.remove(model);
            } else {
                var message = error;
                serverPulls.compute(model, (key, pull) -> (pull != null ? pull : PullStatus.started(model)).failed(message));
            }
        });
    }

    /**
     * Applies each streamed progress line to the model's {@link PullStatus}; returns an error message or null.
     */
    private String streamPull(HttpResponse<java.util.stream.Stream<String>> response,
                              Map<String, PullStatus> serverPulls, String model) {
        try (var lines = response.body()) {
            if (response.statusCode() != 200) {
                String body = lines.collect(Collectors.joining("\n"));
                return errorMessage(response.statusCode(), body);
            }
            // Ollama reports progress per layer (digest); overall progress is the sum across layers.
            Map<String, long[]> layers = new java.util.LinkedHashMap<>();
            for (var line : (Iterable<String>) lines::iterator) {
                if (line.isBlank()) continue;
                JsonNode event;
                try {
                    event = mapper.readTree(line);
                } catch (Exception e) {
                    continue;
                }
                if (event.path("error").isTextual()) {
                    return event.path("error").asText();
                }
                if (event.path("digest").isTextual() && event.path("total").asLong() > 0) {
                    layers.put(event.path("digest").asText(),
                            new long[]{event.path("completed").asLong(), event.path("total").asLong()});
                }
                long completed = layers.values().stream().mapToLong(layer -> layer[0]).sum();
                long total = layers.values().stream().mapToLong(layer -> layer[1]).sum();
                String status = event.path("status").asText("");
                serverPulls.put(model, new PullStatus(model, status, completed, total, null, Instant.now()));
            }
        }
        return null;
    }

    public void delete(String serverName, String model) {
        var server = ollamaServer(serverName);
        requireModelName(model);
        send(server, request(server, "/api/delete")
                .method("DELETE", HttpRequest.BodyPublishers.ofString(json(Map.of("model", model)))), "Delete");
    }

    /**
     * Unloads a model from memory, like {@code ollama stop}: a generate request with {@code keep_alive: 0}, or an
     * embed request for embedding models, which do not generate.
     */
    public void stop(String serverName, String model) {
        var server = ollamaServer(serverName);
        requireModelName(model);
        var body = json(Map.of("model", model, "keep_alive", 0));
        try {
            send(server, request(server, "/api/generate").POST(HttpRequest.BodyPublishers.ofString(body)), "Stop");
        } catch (IllegalStateException e) {
            if (!e.getMessage().contains(NO_GENERATE)) throw e;
            send(server, request(server, "/api/embed").POST(HttpRequest.BodyPublishers.ofString(body)), "Stop");
        }
    }

    /**
     * Loads a model into memory in the background, like {@code ollama run} without a prompt: a generate request
     * with only the model, or an embed request without input for embedding models, which do not generate.
     * Progress is reported through {@link AvailableModel#loading()}.
     */
    public void load(String serverName, String model) {
        var server = ollamaServer(serverName);
        requireModelName(model);
        var serverLoads = loads.computeIfAbsent(server.name(), name -> new ConcurrentHashMap<>());
        // Atomic, so that two requests cannot both start the same load; a failed load may be retried.
        serverLoads.compute(model, (key, load) -> {
            if (load != null && load.error() == null) {
                throw new IllegalStateException(model + " is already being loaded");
            }
            return LoadStatus.started();
        });

        // No request timeout: Ollama answers only once the model is in memory, which can take minutes.
        var body = json(Map.of("model", model));
        var client = clients.get(server);
        Thread.ofVirtual().name("load-" + model).start(() -> {
            String error;
            try {
                var response = client.send(loadRequest(server, "/api/generate", body), HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 400 && response.body().contains(NO_GENERATE)) {
                    response = client.send(loadRequest(server, "/api/embed", body), HttpResponse.BodyHandlers.ofString());
                }
                error = response.statusCode() == 200 ? null : errorMessage(response);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                error = "Load interrupted";
            } catch (Exception e) {
                error = "Connection failed";
            }
            if (error == null) {
                serverLoads.remove(model);
            } else {
                serverLoads.put(model, LoadStatus.failed(error));
            }
        });
    }

    private HttpRequest loadRequest(DashboardProperties.Server server, String path, String body) {
        return request(server, path)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json")
                .build();
    }

    private void send(DashboardProperties.Server server, HttpRequest.Builder builder, String action) {
        var request = builder
                .timeout(Duration.ofSeconds(properties.timeoutSeconds()))
                .header("Content-Type", "application/json")
                .build();
        HttpResponse<String> response;
        try {
            response = clients.get(server).send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(action + " interrupted");
        } catch (Exception e) {
            throw new IllegalStateException("Connection failed or timed out");
        }
        if (response.statusCode() != 200) {
            throw new IllegalStateException(errorMessage(response));
        }
    }

    private DashboardProperties.Server server(String name) {
        return properties.servers().stream()
                .filter(server -> server.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown server: " + name));
    }

    /** Pulls, loads, stops and deletes exist only in Ollama's API. */
    private DashboardProperties.Server ollamaServer(String name) {
        var server = server(name);
        if (server.api() != DashboardProperties.Api.OLLAMA) {
            throw new IllegalArgumentException(name + " is not an Ollama server");
        }
        return server;
    }

    private static void requireModelName(String model) {
        if (model == null || !MODEL_NAME.matcher(model).matches()) {
            throw new IllegalArgumentException("Invalid model name");
        }
    }

    private HttpRequest.Builder request(DashboardProperties.Server server, String path) {
        var builder = HttpRequest.newBuilder(URI.create(server.url().toString().replaceAll("/+$", "") + path));
        if (server.token() != null && !server.token().isBlank()) {
            builder.header("Authorization", "Bearer " + server.token());
        }
        return builder;
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String errorMessage(HttpResponse<String> response) {
        return errorMessage(response.statusCode(), response.body());
    }

    private String errorMessage(int statusCode, String body) {
        try {
            var error = mapper.readTree(body).path("error");
            if (error.isTextual() && !error.asText().isBlank()) {
                return "Ollama returned HTTP " + statusCode + ": " + error.asText();
            }
        } catch (Exception ignored) {
            // Fall through to the generic message.
        }
        return "Ollama returned HTTP " + statusCode;
    }

    private List<PullStatus> pulls(DashboardProperties.Server server) {
        var serverPulls = pulls.getOrDefault(server.name(), Map.of());
        var cutoff = Instant.now().minus(FAILED_PULL_RETENTION);
        serverPulls.values().removeIf(pull -> pull.error() != null && pull.updatedAt().isBefore(cutoff));
        return serverPulls.values().stream()
                .sorted(java.util.Comparator.comparing(PullStatus::model))
                .toList();
    }

    private Map<String, LoadStatus> loads(DashboardProperties.Server server) {
        var serverLoads = loads.getOrDefault(server.name(), Map.of());
        var cutoff = Instant.now().minus(FAILED_PULL_RETENTION);
        serverLoads.values().removeIf(load -> load.error() != null && load.updatedAt().isBefore(cutoff));
        return serverLoads;
    }

    private CompletableFuture<ServerStatus> fetch(DashboardProperties.Server server) {
        if (server.api() == DashboardProperties.Api.OPENAI) {
            return fetchOpenAi(server);
        }
        var loaded = get(server, "/api/ps");
        var available = get(server, "/api/tags");
        return loaded.thenCombine(available, (ps, tags) -> {
            if (ps.error() != null) {
                return status(server, List.of(), ps.error(), List.of(), null);
            }
            List<LoadedModel> models;
            try {
                models = parseLoaded(ps.body());
            } catch (Exception e) {
                return status(server, List.of(), "Invalid Ollama response", List.of(), null);
            }
            if (tags.error() != null) {
                return status(server, models, null, List.of(), tags.error());
            }
            try {
                return status(server, models, null, parseAvailable(tags.body(), models, loads(server)), null);
            } catch (Exception e) {
                return status(server, models, null, List.of(), "Invalid Ollama response");
            }
        });
    }

    /**
     * An OpenAI-compatible server serves the models it lists, so they count as installed and loaded. Strata also
     * reports {@code /v1/telemetry}; servers without it just have no telemetry.
     */
    private CompletableFuture<ServerStatus> fetchOpenAi(DashboardProperties.Server server) {
        var listed = get(server, "/v1/models");
        var reported = get(server, "/v1/telemetry");
        return listed.thenCombine(reported, (response, telemetryResponse) -> {
            if (response.error() != null) {
                return status(server, List.of(), response.error(), List.of(), null);
            }
            List<String> names;
            try {
                names = parseOpenAiModels(response.body());
            } catch (Exception e) {
                return status(server, List.of(), "Invalid server response", List.of(), null);
            }
            var telemetry = telemetryResponse.error() == null ? parseTelemetry(telemetryResponse.body()) : null;
            // The telemetry's context belongs to its model; with a single model the names may still differ.
            var models = names.stream()
                    .map(name -> new LoadedModel(name, 0, 0, telemetry != null
                            && (names.size() == 1 || name.equals(telemetry.model())) ? telemetry.context() : 0,
                            "—", "—", "—", null))
                    .toList();
            var available = names.stream()
                    .map(name -> new AvailableModel(name, 0, "—", "—", "—", true, false, null, null))
                    .toList();
            return status(server, models, null, available, null, telemetry);
        });
    }

    /** Strata's {@code /v1/telemetry}, or null when it is not valid telemetry. Missing numbers are 0. */
    private Telemetry parseTelemetry(String json) {
        try {
            JsonNode body = mapper.readTree(json);
            if (body == null || !body.isObject() || !body.path("model").isObject()) return null;
            List<Device> devices = new ArrayList<>();
            for (JsonNode d : body.path("devices")) {
                devices.add(new Device(d.path("name").asText("GPU " + d.path("index").asInt(devices.size())),
                        d.path("mem_used").asLong(), d.path("mem_total").asLong(), d.path("util").asInt(),
                        d.path("temp").asDouble(), d.path("power").asDouble()));
            }
            var work = body.path("work");
            var last = body.path("recent").path(0);
            double decodeMs = last.path("decode_ms").asDouble();
            double lastTokS = decodeMs > 0 ? last.path("output_tokens").asLong() * 1000.0 / decodeMs : 0;
            return new Telemetry(body.path("instance").path("state").asText("—"),
                    body.path("model").path("id").asText(null), body.path("model").path("context").asLong(),
                    work.path("active").asInt(), work.path("slots_effective").asInt(), work.path("queued").asInt(),
                    lastTokS, body.path("ram").path("used").asLong(), body.path("ram").path("total").asLong(),
                    body.path("totals").path("requests").asLong(), body.path("totals").path("output_tokens").asLong(),
                    List.copyOf(devices));
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> parseOpenAiModels(String json) throws Exception {
        JsonNode body = mapper.readTree(json);
        if (body == null || !body.path("data").isArray()) throw new IllegalArgumentException();
        List<String> names = new ArrayList<>();
        for (JsonNode m : body.path("data")) {
            if (!m.isObject() || !m.path("id").isTextual()) throw new IllegalArgumentException();
            names.add(m.path("id").asText());
        }
        names.sort(null);
        return List.copyOf(names);
    }

    private CompletableFuture<Response> get(DashboardProperties.Server server, String path) {
        var request = request(server, path).timeout(Duration.ofSeconds(properties.timeoutSeconds())).GET().build();
        HttpClient client = clients.get(server);
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .orTimeout(properties.timeoutSeconds(), java.util.concurrent.TimeUnit.SECONDS)
                .handle((response, failure) -> {
                    if (failure != null) return new Response(null, "Connection failed or timed out");
                    if (response.statusCode() != 200)
                        return new Response(null, serverKind(server) + " returned HTTP " + response.statusCode());
                    return new Response(response.body(), null);
                });
    }

    private static String serverKind(DashboardProperties.Server server) {
        return server.api() == DashboardProperties.Api.OLLAMA ? "Ollama" : "Server";
    }

    private List<LoadedModel> parseLoaded(String json) throws Exception {
        JsonNode body = mapper.readTree(json);
        if (body == null || !body.path("models").isArray()) throw new IllegalArgumentException();
        List<LoadedModel> models = new ArrayList<>();
        for (JsonNode m : body.path("models")) {
            if (!m.isObject() || !m.path("name").isTextual()) throw new IllegalArgumentException();
            String name = m.path("name").asText();
            models.add(new LoadedModel(name, m.path("size").asLong(),
                    m.path("size_vram").asLong(), m.path("context_length").asLong(),
                    m.path("details").path("parameter_size").asText("—"),
                    m.path("details").path("quantization_level").asText("—"), m.path("expires_at").asText("—"),
                    links.url(name)));
        }
        return List.copyOf(models);
    }

    private List<AvailableModel> parseAvailable(String json, List<LoadedModel> loaded,
                                                Map<String, LoadStatus> loads) throws Exception {
        JsonNode body = mapper.readTree(json);
        if (body == null || !body.path("models").isArray()) throw new IllegalArgumentException();
        var loadedNames = loaded.stream().map(LoadedModel::name).collect(Collectors.toSet());
        List<AvailableModel> models = new ArrayList<>();
        for (JsonNode m : body.path("models")) {
            if (!m.isObject() || !m.path("name").isTextual()) throw new IllegalArgumentException();
            String name = m.path("name").asText();
            var load = loadedNames.contains(name) ? null : loads.get(name);
            models.add(new AvailableModel(name, m.path("size").asLong(),
                    m.path("details").path("parameter_size").asText("—"),
                    m.path("details").path("quantization_level").asText("—"),
                    m.path("modified_at").asText("—"), loadedNames.contains(name),
                    load != null && load.error() == null, load != null ? load.error() : null, links.url(name)));
        }
        models.sort(java.util.Comparator.comparing(AvailableModel::name));
        return List.copyOf(models);
    }

    private ServerStatus status(DashboardProperties.Server server, List<LoadedModel> models, String error,
                                List<AvailableModel> available, String availableError) {
        return status(server, models, error, available, availableError, null);
    }

    private ServerStatus status(DashboardProperties.Server server, List<LoadedModel> models, String error,
                                List<AvailableModel> available, String availableError, Telemetry telemetry) {
        return new ServerStatus(server.name(), server.url().toString(), server.api(), models, error,
                Instant.now().toString(), available, availableError, pulls(server), telemetry);
    }

    private record Response(String body, String error) {
    }

    public record ServerStatus(String name, String url, DashboardProperties.Api api, List<LoadedModel> models,
                               String error, String checkedAt, List<AvailableModel> available, String availableError,
                               List<PullStatus> pulls, Telemetry telemetry) {
        /** Only Ollama servers can pull, load, stop and delete models. */
        public boolean isOllama() {
            return api == DashboardProperties.Api.OLLAMA;
        }

        /** Whether a VRAM figure is known: Ollama reports it per model, Strata per GPU in its telemetry. */
        public boolean isVramReported() {
            return isOllama() || telemetry != null;
        }

        public String getVram() {
            if (telemetry != null) {
                return gib(telemetry.devices().stream().mapToLong(Device::memUsed).sum());
            }
            return gib(models.stream().mapToLong(LoadedModel::vram).sum());
        }
    }

    public record LoadedModel(String name, long size, long vram, long context, String parameters, String quantization,
                              String expiresAt, String libraryUrl) {
        public String getSizeLabel() {
            return size > 0 ? gib(size) : "—";
        }

        public String getVramLabel() {
            return size > 0 ? gib(vram) : "—";
        }

        public String getGpuShare() {
            return size > 0 ? Math.round(100.0 * vram / size) + "%" : "—";
        }
    }

    public record AvailableModel(String name, long size, String parameters, String quantization, String modifiedAt,
                                 boolean loaded, boolean loading, String loadError, String libraryUrl) {
        public String getSizeLabel() {
            return size > 0 ? gib(size) : "—";
        }
    }

    /** What Strata reports about its engine; {@code lastTokS} is the answer speed of the latest request. */
    public record Telemetry(String state, String model, long context, int active, int slots, int queued,
                            double lastTokS, long ramUsed, long ramTotal, long requests, long outputTokens,
                            List<Device> devices) {
        public String getLastSpeedLabel() {
            return lastTokS > 0 ? String.format(Locale.ROOT, "%.1f tok/s", lastTokS) : "—";
        }

        public String getRamLabel() {
            return ramTotal > 0 ? gib(ramUsed) + " / " + gib(ramTotal) : "—";
        }
    }

    public record Device(String name, long memUsed, long memTotal, int util, double temp, double power) {
        public String getMemoryLabel() {
            return memTotal > 0 ? gib(memUsed) + " / " + gib(memTotal) : "—";
        }

        public String getTempLabel() {
            return temp > 0 ? String.format(Locale.ROOT, "%.0f °C", temp) : "—";
        }

        public String getPowerLabel() {
            return power > 0 ? String.format(Locale.ROOT, "%.0f W", power) : "—";
        }
    }

    public record PullStatus(String model, String status, long completed, long total, String error,
                             Instant updatedAt) {
        static PullStatus started(String model) {
            return new PullStatus(model, "starting", 0, 0, null, Instant.now());
        }

        PullStatus failed(String error) {
            return new PullStatus(model, status, completed, total, error, Instant.now());
        }

        /** Overall download progress in percent, or -1 while the size is still unknown. */
        public int getPercent() {
            return total > 0 ? (int) Math.min(100, completed * 100 / total) : -1;
        }

        public String getProgressLabel() {
            return total > 0 ? gib(completed) + " / " + gib(total) : "";
        }
    }

    private record LoadStatus(String error, Instant updatedAt) {
        static LoadStatus started() {
            return new LoadStatus(null, Instant.now());
        }

        static LoadStatus failed(String error) {
            return new LoadStatus(error, Instant.now());
        }
    }

    private static String gib(long bytes) {
        return String.format(Locale.ROOT, "%.2f GiB", bytes / 1073741824.0);
    }
}
