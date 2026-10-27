package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Starts and stops the Docker containers of the {@code dashboard.servers} entries that name one, through the
 * Docker API at {@code myai.docker-url} (in Compose a socket proxy that allows only these calls). Without that
 * URL there are no containers.
 * <p>
 * A container's context size is kept in {@code containers/<container>.context} in {@code myai.data-dir}; in Compose,
 * Strata's entrypoint reads it from there (the volume is mounted into it read-only) and passes it on as {@code CONTEXT}.
 */
@Service
public class ContainerService {
    private final DashboardProperties properties;
    private final ObjectMapper mapper;
    public static final int MIN_CONTEXT = 1024;
    public static final int MAX_CONTEXT = 2_097_152;

    private final String dockerUrl;
    private final Path settingsDir;
    private final HttpClient client;
    // Stops and restarts take as long as the container's stop timeout (Strata: two minutes), so they run in the
    // background; container name to what is under way ("stopping", "restarting").
    private final Map<String, String> pending = new ConcurrentHashMap<>();
    private final Map<String, String> errors = new ConcurrentHashMap<>();

    public ContainerService(DashboardProperties properties, ObjectMapper mapper,
                            @Value("${myai.docker-url:}") String dockerUrl,
                            @Value("${myai.data-dir:data}") Path dataDir) {
        this.properties = properties;
        this.mapper = mapper;
        this.dockerUrl = dockerUrl == null ? "" : dockerUrl.replaceAll("/+$", "");
        this.settingsDir = dataDir.resolve("containers");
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
        inBackground(container(serverName), "stop", "stopping");
    }

    /**
     * Saves the context size the container starts with and, if it is running, restarts it so that it takes effect.
     * Returns whether it restarts.
     */
    public boolean setContext(String serverName, int tokens) {
        if (tokens < MIN_CONTEXT || tokens > MAX_CONTEXT) {
            throw new IllegalArgumentException("Context must be " + MIN_CONTEXT + " to " + MAX_CONTEXT + " tokens");
        }
        var container = container(serverName);
        if (pending.containsKey(container)) {
            throw new IllegalStateException(container + " is " + pending.get(container));
        }
        writeContext(container, tokens);
        if (!status(container).join().isRunning()) return false;
        inBackground(container, "restart", "restarting");
        return true;
    }

    private void inBackground(String container, String action, String activity) {
        var other = pending.putIfAbsent(container, activity);
        if (other != null) {
            throw new IllegalStateException(container + " is already " + other);
        }
        errors.remove(container);
        Thread.ofVirtual().name(action + "-" + container).start(() -> {
            try {
                send(container, action, Duration.ofMinutes(5));
            } catch (IllegalStateException e) {
                errors.put(container, e.getMessage());
            } finally {
                pending.remove(container);
            }
        });
    }

    /** The saved context size, or empty when none is saved (then the container's own setting applies). */
    private OptionalInt context(String container) {
        var file = contextFile(container);
        if (!Files.exists(file)) return OptionalInt.empty();
        try {
            return OptionalInt.of(Integer.parseInt(Files.readString(file).strip()));
        } catch (IOException | NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    private void writeContext(String container, int tokens) {
        var file = contextFile(container);
        try {
            Files.createDirectories(settingsDir);
            // Write next to the target and move, so the container never reads a half-written file.
            // Readable by everyone: the container may read it as another user (temp files are owner-only).
            var temp = Files.createTempFile(settingsDir, container, ".tmp",
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-r--r--")));
            try {
                Files.writeString(temp, tokens + "\n");
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file, e);
        }
    }

    private Path contextFile(String container) {
        return settingsDir.resolve(container + ".context");
    }

    private CompletableFuture<ContainerStatus> status(String container) {
        var request = HttpRequest.newBuilder(URI.create(dockerUrl + "/containers/" + container + "/json"))
                .timeout(Duration.ofSeconds(properties.timeoutSeconds())).GET().build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .orTimeout(properties.timeoutSeconds(), TimeUnit.SECONDS)
                .handle((response, failure) -> {
                    var activity = pending.get(container);
                    var context = context(container);
                    if (failure != null) {
                        return new ContainerStatus(container, "unknown", activity, context, "Docker API unreachable");
                    }
                    if (response.statusCode() != 200) {
                        return new ContainerStatus(container, "unknown", activity, context, dockerError(response));
                    }
                    try {
                        var state = mapper.readTree(response.body()).path("State").path("Status").asText("unknown");
                        return new ContainerStatus(container, state, activity, context, errors.get(container));
                    } catch (Exception e) {
                        return new ContainerStatus(container, "unknown", activity, context, "Invalid Docker response");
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

    /**
     * {@code state} is Docker's (running, exited, restarting, …); {@code activity} what the app is doing to it
     * (stopping, restarting) or null; {@code context} the saved context size, empty if none is saved.
     */
    public record ContainerStatus(String name, String state, String activity, OptionalInt context, String error) {
        public boolean isRunning() {
            return "running".equals(state) || "restarting".equals(state);
        }

        public boolean isBusy() {
            return activity != null;
        }

        public Integer getContextTokens() {
            return context.isPresent() ? context.getAsInt() : null;
        }
    }
}
