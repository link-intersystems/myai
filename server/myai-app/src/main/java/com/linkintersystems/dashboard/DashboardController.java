package com.linkintersystems.dashboard;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.concurrent.CompletableFuture;

@Controller
public class DashboardController {
    // Lines of log shown when the logs are opened.
    private static final int LOG_TAIL = 300;

    private final OllamaService service;
    private final ContainerService containers;
    private final DashboardProperties properties;
    private final GpuService gpus;

    public DashboardController(OllamaService service, ContainerService containers, DashboardProperties properties,
                               GpuService gpus) {
        this.service = service;
        this.containers = containers;
        this.properties = properties;
        this.gpus = gpus;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("refreshSeconds", properties.refreshSeconds());
        populate(model);
        return "dashboard";
    }

    @GetMapping("/dashboard/servers")
    public String servers(Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        populate(model);
        return "dashboard :: servers";
    }

    @PostMapping("/dashboard/servers/{server}/pull")
    public ResponseEntity<Void> pull(@PathVariable String server, @RequestParam String model) {
        service.pull(server, model);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/dashboard/servers/{server}/load")
    public ResponseEntity<Void> load(@PathVariable String server, @RequestParam String model) {
        service.load(server, model);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/dashboard/servers/{server}/stop")
    public ResponseEntity<Void> stop(@PathVariable String server, @RequestParam String model) {
        service.stop(server, model);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/dashboard/servers/{server}/container/start")
    public ResponseEntity<Void> startContainer(@PathVariable String server) {
        containers.start(server);
        return ResponseEntity.noContent().build();
    }

    /** Returns at once; the container's status shows the stop until it is done. */
    @PostMapping("/dashboard/servers/{server}/container/stop")
    public ResponseEntity<Void> stopContainer(@PathVariable String server) {
        containers.stop(server);
        return ResponseEntity.accepted().build();
    }

    /**
     * Saves the context size, the GPU roles (e.g. 0=helper,1=main) and the model (family/model) the container starts with (a missing parameter
     * is kept, each setting named in {@code reset} goes back to .env), or, for an Ollama server, only its devices (cpu
     * or GPU cards such as 0,2; {@code reset=devices} goes back to the compose file); a running container restarts
     * in the background.
     */
    @PutMapping("/dashboard/servers/{server}/container/settings")
    public ResponseEntity<Void> configureContainer(@PathVariable String server,
                                                   @RequestParam(required = false) Integer tokens,
                                                   @RequestParam(name = "gpu-roles", required = false) String gpuRoles,
                                                   @RequestParam(required = false) String model,
                                                   @RequestParam(required = false) String devices,
                                                   @RequestParam(required = false) Integer parallel,
                                                   @RequestParam(required = false) java.util.Set<String> reset) {
        var resets = reset == null ? java.util.Set.<String>of() : reset;
        boolean restarts;
        if (devices != null || resets.contains("devices")) {
            if (tokens != null || gpuRoles != null || model != null || parallel != null || resets.size() > 1
                    || (devices != null && !resets.isEmpty())) {
                throw new IllegalArgumentException("Devices are set on their own");
            }
            restarts = containers.configureDevices(server, devices);
        } else {
            restarts = containers.configure(server, tokens, gpuRoles, model, parallel, resets);
        }
        return restarts ? ResponseEntity.accepted().build() : ResponseEntity.noContent().build();
    }

    /**
     * Streams the container's log as server-sent events, one line each, with the line's Docker time as the event id.
     * The stream ends when the container stops; the browser then reconnects with that id in Last-Event-ID and
     * gets the lines after it, so a restart is followed without repeating lines.
     */
    @GetMapping(path = "/dashboard/servers/{server}/container/logs", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter containerLogs(@PathVariable String server,
                                    @RequestHeader(name = "Last-Event-ID", required = false) String lastEventId,
                                    HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        // nginx would otherwise hold the events back in its buffer.
        response.setHeader("X-Accel-Buffering", "no");
        Instant since;
        try {
            since = lastEventId == null || lastEventId.isBlank() ? null : Instant.parse(lastEventId);
        } catch (DateTimeParseException e) {
            since = null;
        }
        var from = since;
        var emitter = new SseEmitter(Duration.ofHours(1).toMillis());
        var follower = Thread.ofVirtual().name("logs-" + server).unstarted(() -> {
            try {
                containers.followLogs(server, from, LOG_TAIL, (time, text) -> {
                    var event = SseEmitter.event().data(text);
                    emitter.send(time == null ? event : event.id(time.toString()));
                });
                emitter.complete();
            } catch (IOException e) {
                // The browser went away, or the stream was interrupted because it did.
                emitter.completeWithError(e);
            } catch (RuntimeException e) {
                try {
                    // Retry slower: the cause (Docker unreachable, no container) does not go away at once.
                    emitter.send(SseEmitter.event().name("problem").data(String.valueOf(e.getMessage()))
                            .reconnectTime(Duration.ofSeconds(10).toMillis()));
                    emitter.complete();
                } catch (IOException gone) {
                    emitter.completeWithError(gone);
                }
            }
        });
        // Docker's follow blocks until the next line; interrupting ends it when the browser goes away.
        emitter.onCompletion(follower::interrupt);
        emitter.onTimeout(follower::interrupt);
        emitter.onError(failure -> follower.interrupt());
        follower.start();
        return emitter;
    }

    @DeleteMapping("/dashboard/servers/{server}/models")
    public ResponseEntity<Void> delete(@PathVariable String server, @RequestParam String model) {
        service.delete(server, model);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<String> failed(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(e.getMessage());
    }

    private void populate(Model model) {
        var statuses = CompletableFuture.supplyAsync(containers::statuses);
        var servers = service.snapshot();
        var containerStatuses = statuses.join();
        var cards = gpus.gpus();
        // What each card shows while collapsed.
        var glances = new java.util.HashMap<String, ServerGlance>();
        servers.forEach(server -> glances.put(server.name(),
                ServerGlance.of(server, containerStatuses.get(server.name()), cards)));
        model.addAttribute("servers", servers);
        model.addAttribute("glances", glances);
        model.addAttribute("containers", containerStatuses);
        model.addAttribute("containerModels", containers.models());
        model.addAttribute("containerGpus", containers.gpus());
        model.addAttribute("containerGpuRoles", containers.gpuRoles());
        model.addAttribute("maxParallel", ContainerService.MAX_PARALLEL);
    }
}
