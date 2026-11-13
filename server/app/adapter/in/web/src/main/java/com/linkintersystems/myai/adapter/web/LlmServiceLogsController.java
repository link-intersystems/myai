package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.FollowLlmServiceLogsPort;
import java.io.IOException;
import java.util.Objects;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public final class LlmServiceLogsController {

    private static final long NO_TIMEOUT = 0L;

    private final FollowLlmServiceLogsPort logs;

    public LlmServiceLogsController(FollowLlmServiceLogsPort logs) {
        this.logs = Objects.requireNonNull(logs, "logs");
    }

    @GetMapping(path = "/services/{id}/logs", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter logs(@PathVariable String id, @RequestParam(defaultValue = "200") int tail) {
        LlmServiceId serviceId = new LlmServiceId(id);
        SseEmitter emitter = new SseEmitter(NO_TIMEOUT);
        Thread.ofVirtual().name("logs-" + id).start(() -> stream(serviceId, Math.clamp(tail, 0, 5000), emitter));
        return emitter;
    }

    private void stream(LlmServiceId id, int tail, SseEmitter emitter) {
        try {
            logs.follow(id, tail, line -> send(emitter, line));
            emitter.complete();
        } catch (RuntimeException e) {
            emitter.completeWithError(e);
        }
    }

    private boolean send(SseEmitter emitter, String line) {
        try {
            emitter.send(SseEmitter.event().data(line));
            return true;
        } catch (IOException | IllegalStateException e) {
            return false;
        }
    }
}
