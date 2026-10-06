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
import java.util.stream.Collectors;

@Service
public class OllamaService {
    private final DashboardProperties properties;
    private final ObjectMapper mapper;
    private final Map<DashboardProperties.Server, HttpClient> clients;

    public OllamaService(DashboardProperties properties, ObjectMapper mapper, SslBundles sslBundles) {
        this.properties = properties;
        this.mapper = mapper;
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

    private CompletableFuture<ServerStatus> fetch(DashboardProperties.Server server) {
        var endpoint = URI.create(server.url().toString().replaceAll("/+$", "") + "/api/ps");
        var builder = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(properties.timeoutSeconds())).GET();

        if (server.token() != null && !server.token().isBlank()) {
            builder.header("Authorization", "Bearer " + server.token());
        }

        var request = builder.build();
        HttpClient client = clients.get(server);
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .orTimeout(properties.timeoutSeconds(), java.util.concurrent.TimeUnit.SECONDS)
                .handle((response, failure) -> {
                    if (failure != null) {
                        return status(server, List.of(), "Connection failed or timed out");
                    }
                    if (response.statusCode() != 200)
                        return status(server, List.of(), "Ollama returned HTTP " + response.statusCode());
                    try {
                        JsonNode body = mapper.readTree(response.body());
                        if (body == null || !body.path("models").isArray()) throw new IllegalArgumentException();
                        List<LoadedModel> models = new ArrayList<>();
                        for (JsonNode m : body.path("models")) {
                            if (!m.isObject() || !m.path("name").isTextual()) throw new IllegalArgumentException();
                            models.add(new LoadedModel(m.path("name").asText(), m.path("size").asLong(),
                                    m.path("size_vram").asLong(), m.path("context_length").asLong(),
                                    m.path("details").path("parameter_size").asText("—"),
                                    m.path("details").path("quantization_level").asText("—"), m.path("expires_at").asText("—")));
                        }
                        return status(server, List.copyOf(models), null);
                    } catch (Exception e) {
                        return status(server, List.of(), "Invalid Ollama response");
                    }
                });
    }

    private ServerStatus status(DashboardProperties.Server server, List<LoadedModel> models, String error) {
        return new ServerStatus(server.name(), server.url().toString(), models, error, Instant.now().toString());
    }

    public record ServerStatus(String name, String url, List<LoadedModel> models, String error, String checkedAt) {
        public String getVram() {
            return gib(models.stream().mapToLong(LoadedModel::vram).sum());
        }
    }

    public record LoadedModel(String name, long size, long vram, long context, String parameters, String quantization,
                              String expiresAt) {
        public String getSizeLabel() {
            return gib(size);
        }

        public String getVramLabel() {
            return gib(vram);
        }

        public String getGpuShare() {
            return size > 0 ? Math.round(100.0 * vram / size) + "%" : "—";
        }
    }

    private static String gib(long bytes) {
        return String.format(Locale.ROOT, "%.2f GiB", bytes / 1073741824.0);
    }
}
