package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Starts and stops the Docker containers of the {@code dashboard.servers} entries that name one, through the
 * Docker API at {@code myai.docker-url} (in Compose a socket proxy that allows only these calls). Without that
 * URL there are no containers.
 */
@Service
public class ContainerService {
    private final DashboardProperties properties;
    private final ObjectMapper mapper;
    private final String dockerUrl;
    private final HttpClient client;
    // Stops take as long as the container's stop timeout (Strata: two minutes), so they run in the background.
    private final Map<String, String> stopping = new ConcurrentHashMap<>();
    private final Map<String, String> errors = new ConcurrentHashMap<>();

    public ContainerService(DashboardProperties properties, ObjectMapper mapper,
                            @Value("${myai.docker-url:}") String dockerUrl) {
        this.properties = properties;
        this.mapper = mapper;
        this.dockerUrl = dockerUrl == null ? "" : dockerUrl.replaceAll("/+$", "");
        this.client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(properties.timeoutSeconds()))
                .build();
    }

    /** Server name to its container's status, for the servers that have a container. */
    public Map<String, ContainerStatus> statuses() {
        if (dockerUrl.isEmpty()) return Map.of();
        var requests = new LinkedHashMap<String, CompletableFuture<ContainerStatus>>();
        properties.servers().stream().filter(server -> server.container() != null)
                .forEach(server -> requests.put(server.name(), status(server.container())));
        var statuses = new LinkedHashMap<String, ContainerStatus>();
        requests.forEach((name, request) -> statuses.put(name, request.join()));
        return statuses;
    }

    public void start(String serverName) {
        var container = container(serverName);
        errors.remove(container);
        send(container, "start", Duration.ofSeconds(30));
    }

    public void stop(String serverName) {
        var container = container(serverName);
        if (stopping.putIfAbsent(container, "stopping") != null) {
            throw new IllegalStateException(container + " is already stopping");
        }
        errors.remove(container);
        Thread.ofVirtual().name("stop-" + container).start(() -> {
            try {
                send(container, "stop", Duration.ofMinutes(5));
            } catch (IllegalStateException e) {
                errors.put(container, e.getMessage());
            } finally {
                stopping.remove(container);
            }
        });
    }

    private CompletableFuture<ContainerStatus> status(String container) {
        var request = HttpRequest.newBuilder(URI.create(dockerUrl + "/containers/" + container + "/json"))
                .timeout(Duration.ofSeconds(properties.timeoutSeconds())).GET().build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .orTimeout(properties.timeoutSeconds(), TimeUnit.SECONDS)
                .handle((response, failure) -> {
                    var busy = stopping.containsKey(container);
                    if (failure != null) {
                        return new ContainerStatus(container, "unknown", busy, "Docker API unreachable");
                    }
                    if (response.statusCode() != 200) {
                        return new ContainerStatus(container, "unknown", busy, dockerError(response));
                    }
                    try {
                        var state = mapper.readTree(response.body()).path("State").path("Status").asText("unknown");
                        return new ContainerStatus(container, state, busy, errors.get(container));
                    } catch (Exception e) {
                        return new ContainerStatus(container, "unknown", busy, "Invalid Docker response");
                    }
                });
    }

    /** Docker answers 204 when done and 304 when the container already was started or stopped. */
    private void send(String container, String action, Duration timeout) {
        var request = HttpRequest.newBuilder(URI.create(dockerUrl + "/containers/" + container + "/" + action))
                .timeout(timeout).POST(HttpRequest.BodyPublishers.noBody()).build();
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(action + " interrupted");
        } catch (Exception e) {
            throw new IllegalStateException("Docker API unreachable");
        }
        if (response.statusCode() != 204 && response.statusCode() != 304) {
            throw new IllegalStateException(dockerError(response));
        }
    }

    private String container(String serverName) {
        if (dockerUrl.isEmpty()) {
            throw new IllegalStateException("Docker access is not configured (myai.docker-url)");
        }
        var server = properties.servers().stream().filter(s -> s.name().equals(serverName)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown server: " + serverName));
        if (server.container() == null) {
            throw new IllegalArgumentException(serverName + " has no container");
        }
        return server.container();
    }

    private String dockerError(HttpResponse<String> response) {
        try {
            var message = mapper.readTree(response.body()).path("message");
            if (message.isTextual() && !message.asText().isBlank()) {
                return "Docker returned HTTP " + response.statusCode() + ": " + message.asText();
            }
        } catch (Exception ignored) {
            // Fall through to the generic message.
        }
        return "Docker returned HTTP " + response.statusCode();
    }

    /** {@code state} is Docker's (running, exited, restarting, …); {@code busy} while a stop is under way. */
    public record ContainerStatus(String name, String state, boolean busy, String error) {
        public boolean isRunning() {
            return "running".equals(state) || "restarting".equals(state);
        }
    }
}
