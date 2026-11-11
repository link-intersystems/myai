package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Starts and stops the Docker containers of the {@code dashboard.servers} entries that name one, through the
 * Docker API at {@code myai.docker-url} (in Compose a socket proxy that allows only these calls). Without that
 * URL there are no containers.
 * <p>
 * A container's settings are kept in {@code myai.data-dir}: the context size in {@code containers/<container>.context},
 * the role of each GPU it uses in {@code containers/<container>.gpu-roles} (e.g. 0=helper,1=main,2=helper), its
 * model in {@code .family} and {@code .model}, the requests it answers beside the first one in {@code .parallel}
 * (0: one at a time; Strata's {@code PARALLEL} is that plus one). In
 * Compose, Strata's entrypoint reads them from there (the volume is mounted into it read-only) and passes them on as
 * {@code CONTEXT}, {@code GPU_ROLES}, {@code FAMILY}, {@code MODEL} and {@code PARALLEL}.
 * <p>
 * An Ollama server's container is given only the devices it runs on, in {@code containers/<container>.devices}:
 * {@code cpu}, or the GPU cards it may use (e.g. 0,2). Its entrypoint turns that into {@code ROCR_VISIBLE_DEVICES}.
 */
@Service
public class ContainerService {
    private final DashboardProperties properties;
    private final ContainerProperties containerProperties;
    private final ObjectMapper mapper;
    public static final int MIN_CONTEXT = 1024;
    public static final int MAX_CONTEXT = 2_097_152;
    // Requests answered beside the first one: 0 is one at a time, 1 the main agent and a subagent, ...
    public static final int MAX_PARALLEL = 7;
    private static final Pattern ANSI_ESCAPE = Pattern.compile("\u001B\\[[0-9;?]*[A-Za-z]");
    // One card (as Strata's monitor numbers them) and its role, e.g. 1=main.
    private static final Pattern GPU_ROLE = Pattern.compile("([0-9]{1,2})=([a-z]{1,20})");
    private static final Pattern GPU_CARD = Pattern.compile("[0-9]{1,2}");
    public static final String CPU = "cpu";

    private final String dockerUrl;
    private final Path settingsDir;
    private final HttpClient client;
    // Stops and restarts take as long as the container's stop timeout (Strata: two minutes), so they run in the
    // background; container name to what is under way ("stopping", "restarting").
    private final Map<String, String> pending = new ConcurrentHashMap<>();
    private final Map<String, String> errors = new ConcurrentHashMap<>();

    public ContainerService(DashboardProperties properties, ContainerProperties containerProperties, ObjectMapper mapper,
                            @Value("${myai.docker-url:}") String dockerUrl,
                            @Value("${myai.data-dir:data}") Path dataDir) {
        this.properties = properties;
        this.containerProperties = containerProperties;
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

    /** Receives a container's log lines; throwing ends the log stream. */
    @FunctionalInterface
    public interface LogSink {
        void line(Instant time, String text) throws IOException;
    }

    /**
     * Follows the container's log until the container stops or {@code sink} throws: the lines after {@code since},
     * or the last {@code tail} lines when it is null. Blocks; interrupting the thread ends it with an IOException.
     */
    public void followLogs(String serverName, Instant since, int tail, LogSink sink) throws IOException {
        var container = container(serverName);
        // Docker's since includes lines at that very time, so the last line already sent would come again.
        var from = since == null ? "&tail=" + tail
                : "&since=" + since.getEpochSecond() + "." + String.format("%09d", since.getNano() + 1);
        var request = HttpRequest.newBuilder(URI.create(dockerUrl + "/containers/" + container
                + "/logs?follow=1&stdout=1&stderr=1&timestamps=1" + from)).GET().build();
        HttpResponse<InputStream> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Log stream interrupted");
        } catch (IOException e) {
            throw new IllegalStateException("Docker API unreachable");
        }
        try (var body = new BufferedInputStream(response.body())) {
            if (response.statusCode() != 200) {
                throw new IllegalStateException(dockerError(response.statusCode(),
                        new String(body.readAllBytes(), StandardCharsets.UTF_8)));
            }
            var lines = new LogLines(sink);
            // A container without a TTY (like Strata) multiplexes stdout and stderr: each frame has an 8-byte
            // header (stream, three zero bytes, payload size); with a TTY the log is the raw text.
            body.mark(8);
            var head = body.readNBytes(8);
            body.reset();
            if (head.length == 8 && head[0] >= 0 && head[0] <= 2 && head[1] == 0 && head[2] == 0 && head[3] == 0) {
                while (true) {
                    var header = body.readNBytes(8);
                    if (header.length < 8) break;
                    lines.add(body.readNBytes(ByteBuffer.wrap(header, 4, 4).getInt()));
                }
            } else {
                var buffer = new byte[8192];
                for (int n; (n = body.read(buffer)) > 0; ) lines.add(Arrays.copyOf(buffer, n));
            }
            lines.flush();
        }
    }

    /** Splits log bytes into lines ("<RFC 3339 time> <text>", as Docker's timestamps=1 writes them). */
    private static final class LogLines {
        private final LogSink sink;
        private final ByteArrayOutputStream line = new ByteArrayOutputStream();

        LogLines(LogSink sink) {
            this.sink = sink;
        }

        void add(byte[] bytes) throws IOException {
            for (var b : bytes) {
                if (b == '\n') {
                    flush();
                } else {
                    line.write(b);
                }
            }
        }

        void flush() throws IOException {
            if (line.size() == 0) return;
            var raw = line.toString(StandardCharsets.UTF_8);
            line.reset();
            var space = raw.indexOf(' ');
            Instant time;
            try {
                time = Instant.parse(space < 0 ? raw : raw.substring(0, space));
            } catch (DateTimeParseException e) {
                time = null;
            }
            var text = time == null ? raw : space < 0 ? "" : raw.substring(space + 1);
            // Progress output redraws its line with carriage returns: keep what it shows last.
            var cr = text.stripTrailing().lastIndexOf('\r');
            if (cr >= 0) text = text.substring(cr + 1);
            sink.line(time, ANSI_ESCAPE.matcher(text).replaceAll("").stripTrailing());
        }
    }

    public void stop(String serverName) {
        inBackground(container(serverName), "stop", "stopping");
    }

    /** The models a container can be given. */
    public List<ContainerProperties.Model> models() {
        return containerProperties.models();
    }

    /** The number of GPUs in the server, cards 0 to gpus - 1. */
    public int gpus() {
        return containerProperties.gpus();
    }

    /** The roles a GPU can be given. */
    public List<String> gpuRoles() {
        return containerProperties.gpuRoles();
    }

    /**
     * Saves the context size, the GPU roles (e.g. 0=helper,1=main), the model (a {@link ContainerProperties.Model#id()})
     * and the number of requests answered beside the first one ({@code parallel}, 0 to {@link #MAX_PARALLEL}) the container
     * starts with (null keeps a setting as it is) and, if it is running, restarts it so that they take effect. Returns
     * whether it restarts.
     */
    public boolean configure(String serverName, Integer tokens, String gpuRoles, String model, Integer parallel) {
        return configure(serverName, tokens, gpuRoles, model, parallel, java.util.Set.of());
    }

    /** The settings that {@code reset} can delete, so that the container's own (.env) value applies again. */
    public static final java.util.Set<String> RESETTABLE = java.util.Set.of("context", "gpu-roles", "model", "parallel");

    /**
     * Like {@link #configure(String, Integer, String, String, Integer)}, and deletes the saved settings named in
     * {@code reset} ({@link #RESETTABLE}), so that the container starts with its own value for them again.
     */
    public boolean configure(String serverName, Integer tokens, String gpuRoles, String model, Integer parallel,
                             java.util.Set<String> reset) {
        if (tokens == null && gpuRoles == null && model == null && parallel == null && reset.isEmpty()) {
            throw new IllegalArgumentException("Nothing to change");
        }
        for (var setting : reset) {
            if (!RESETTABLE.contains(setting)) {
                throw new IllegalArgumentException("Cannot reset " + setting + ", only " + new java.util.TreeSet<>(RESETTABLE));
            }
        }
        if ((tokens != null && reset.contains("context")) || (gpuRoles != null && reset.contains("gpu-roles"))
                || (model != null && reset.contains("model")) || (parallel != null && reset.contains("parallel"))) {
            throw new IllegalArgumentException("A setting cannot be set and reset at once");
        }
        if (parallel != null && (parallel < 0 || parallel > MAX_PARALLEL)) {
            throw new IllegalArgumentException("Parallel requests must be 0 (one at a time) to " + MAX_PARALLEL);
        }
        if (tokens != null && (tokens < MIN_CONTEXT || tokens > MAX_CONTEXT)) {
            throw new IllegalArgumentException("Context must be " + MIN_CONTEXT + " to " + MAX_CONTEXT + " tokens");
        }
        var roles = gpuRoles == null ? null : gpuRoles(gpuRoles);
        var chosen = model == null ? null : models().stream().filter(m -> m.id().equals(model)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown model: " + model));
        var server = server(serverName);
        if (server.api() == DashboardProperties.Api.OLLAMA) {
            throw new IllegalArgumentException(serverName + " is an Ollama server: only its devices can be set");
        }
        var container = server.container();
        requireIdle(container);
        if (tokens != null) write(container, "context", tokens.toString());
        if (roles != null) write(container, "gpu-roles", roles);
        if (parallel != null) write(container, "parallel", parallel.toString());
        if (chosen != null) {
            write(container, "family", chosen.family());
            write(container, "model", chosen.model());
        }
        for (var setting : reset) {
            if (setting.equals("model")) {
                delete(container, "family");
                delete(container, "model");
            } else {
                delete(container, setting);
            }
        }
        if (!status(container).join().isRunning()) return false;
        inBackground(container, "restart", "restarting");
        return true;
    }

    /**
     * Saves the devices an Ollama server's container runs on, {@code cpu} or GPU cards such as {@code 0,2}, or with
     * null deletes them, so that the compose file's setting applies again; if it is running, restarts it so that they
     * take effect. Returns whether it restarts.
     */
    public boolean configureDevices(String serverName, String devices) {
        var normalized = devices == null ? null : devices(devices);
        var server = server(serverName);
        if (server.api() != DashboardProperties.Api.OLLAMA) {
            throw new IllegalArgumentException(serverName + " is not an Ollama server: set its GPU roles instead");
        }
        var container = server.container();
        requireIdle(container);
        if (normalized == null) {
            delete(container, "devices");
        } else {
            write(container, "devices", normalized);
        }
        if (!status(container).join().isRunning()) return false;
        inBackground(container, "restart", "restarting");
        return true;
    }

    /** Checks devices: cpu, or distinct GPU cards below {@code containers.gpus}. Returns the cards in order. */
    private String devices(String devices) {
        if (devices == null) throw new IllegalArgumentException("Nothing to change");
        if (devices.equals(CPU)) return CPU;
        var invalid = new IllegalArgumentException("Devices must be cpu or distinct GPU cards 0 to "
                + (containerProperties.gpus() - 1) + ", e.g. 0,1");
        var cards = new java.util.TreeSet<Integer>();
        for (var card : devices.split(",", -1)) {
            if (!GPU_CARD.matcher(card).matches()) throw invalid;
            var number = Integer.parseInt(card);
            if (number >= containerProperties.gpus() || !cards.add(number)) throw invalid;
        }
        return String.join(",", cards.stream().map(String::valueOf).toList());
    }

    private void requireIdle(String container) {
        if (pending.containsKey(container)) {
            throw new IllegalStateException(container + " is " + pending.get(container));
        }
    }

    /**
     * Checks GPU roles such as 0=helper,1=main,2=helper: one, two or more cards, each at most once, below
     * {@code containers.gpus}, with one of {@code containers.gpu-roles}, and exactly one of them main (if that is a
     * role). Returns them ordered by card.
     */
    private String gpuRoles(String gpuRoles) {
        var byCard = new java.util.TreeMap<Integer, String>();
        var invalid = new IllegalArgumentException("GPU roles must be distinct cards 0 to "
                + (containerProperties.gpus() - 1) + " with a role of " + containerProperties.gpuRoles()
                + ", e.g. 0=helper,1=main");
        for (var entry : gpuRoles.split(",", -1)) {
            var matcher = GPU_ROLE.matcher(entry);
            if (!matcher.matches()) throw invalid;
            var card = Integer.parseInt(matcher.group(1));
            if (card >= containerProperties.gpus() || !containerProperties.gpuRoles().contains(matcher.group(2))
                    || byCard.put(card, matcher.group(2)) != null) {
                throw invalid;
            }
        }
        if (containerProperties.gpuRoles().contains("main")
                && byCard.values().stream().filter("main"::equals).count() != 1) {
            throw new IllegalArgumentException("Exactly one GPU must be main, e.g. 0=helper,1=main,2=helper");
        }
        return String.join(",", byCard.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList());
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
        try {
            return read(container, "context").map(value -> OptionalInt.of(Integer.parseInt(value)))
                    .orElse(OptionalInt.empty());
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    private static Optional<Integer> parseInt(String value) {
        try {
            return Optional.of(Integer.parseInt(value));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** A saved setting, or empty when none is saved. */
    private Optional<String> read(String container, String setting) {
        var file = settingFile(container, setting);
        if (!Files.exists(file)) return Optional.empty();
        try {
            return Optional.of(Files.readString(file).strip()).filter(value -> !value.isEmpty());
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private void write(String container, String setting, String value) {
        var file = settingFile(container, setting);
        try {
            Files.createDirectories(settingsDir);
            // Write next to the target and move, so the container never reads a half-written file.
            // Readable by everyone: the container may read it as another user (temp files are owner-only).
            var temp = Files.createTempFile(settingsDir, container, ".tmp",
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-r--r--")));
            try {
                Files.writeString(temp, value + "\n");
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file, e);
        }
    }

    private void delete(String container, String setting) {
        var file = settingFile(container, setting);
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete " + file, e);
        }
    }

    private Path settingFile(String container, String setting) {
        return settingsDir.resolve(container + "." + setting);
    }

    private CompletableFuture<ContainerStatus> status(String container) {
        var request = HttpRequest.newBuilder(URI.create(dockerUrl + "/containers/" + container + "/json"))
                .timeout(Duration.ofSeconds(properties.timeoutSeconds())).GET().build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .orTimeout(properties.timeoutSeconds(), TimeUnit.SECONDS)
                .handle((response, failure) -> {
                    var activity = pending.get(container);
                    var context = context(container);
                    var gpus = read(container, "gpu-roles").orElse(null);
                    var family = read(container, "family");
                    var model = read(container, "model").flatMap(m -> family.map(f -> f + "/" + m)).orElse(null);
                    var devices = read(container, "devices").orElse(null);
                    var parallel = read(container, "parallel").flatMap(ContainerService::parseInt).orElse(null);
                    if (failure != null) {
                        return new ContainerStatus(container, "unknown", activity, context, gpus, model, devices, parallel, "Docker API unreachable");
                    }
                    if (response.statusCode() != 200) {
                        return new ContainerStatus(container, "unknown", activity, context, gpus, model, devices, parallel, dockerError(response));
                    }
                    try {
                        var state = mapper.readTree(response.body()).path("State").path("Status").asText("unknown");
                        return new ContainerStatus(container, state, activity, context, gpus, model, devices, parallel, errors.get(container));
                    } catch (Exception e) {
                        return new ContainerStatus(container, "unknown", activity, context, gpus, model, devices, parallel, "Invalid Docker response");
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
        return server(serverName).container();
    }

    /** The server, which has a container. */
    private DashboardProperties.Server server(String serverName) {
        if (dockerUrl.isEmpty()) {
            throw new IllegalStateException("Docker access is not configured (myai.docker-url)");
        }
        var server = properties.servers().stream().filter(s -> s.name().equals(serverName)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown server: " + serverName));
        if (server.container() == null) {
            throw new IllegalArgumentException(serverName + " has no container");
        }
        return server;
    }

    private String dockerError(HttpResponse<String> response) {
        return dockerError(response.statusCode(), response.body());
    }

    private String dockerError(int status, String body) {
        try {
            var message = mapper.readTree(body).path("message");
            if (message.isTextual() && !message.asText().isBlank()) {
                return "Docker returned HTTP " + status + ": " + message.asText();
            }
        } catch (Exception ignored) {
            // Fall through to the generic message.
        }
        return "Docker returned HTTP " + status;
    }

    /**
     * {@code state} is Docker's (running, exited, restarting, …); {@code activity} what the app is doing to it
     * (stopping, restarting) or null; {@code context} the saved context size, empty if none is saved; {@code gpuRoles}
     * the saved GPU roles (e.g. 0=helper,1=main) and {@code model} (family/model), and an Ollama container's
     * {@code devices} (cpu or cards such as 0,2) and the saved {@code parallel} requests, null if not saved.
     */
    public record ContainerStatus(String name, String state, String activity, OptionalInt context, String gpuRoles,
                                  String model, String devices, Integer parallel, String error) {
        /** Whether the saved devices include this GPU card; false while none are saved. */
        public boolean usesGpu(int card) {
            return devices != null && !CPU.equals(devices)
                    && Arrays.asList(devices.split(",")).contains(String.valueOf(card));
        }

        public boolean isCpuOnly() {
            return CPU.equals(devices);
        }

        /** The saved role of a card, "off" if the saved roles leave it out, null if no roles are saved. */
        public String roleOf(int card) {
            if (gpuRoles == null) return null;
            return Arrays.stream(gpuRoles.split(",")).filter(e -> e.startsWith(card + "="))
                    .map(e -> e.substring(e.indexOf('=') + 1)).findFirst().orElse("off");
        }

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
