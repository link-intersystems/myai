package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.RequestOutcome;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import com.linkintersystems.myai.port.in.router.RouterResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public final class AuditingRouteRequestPort implements RouteRequestPort {

    private final RouteRequestPort router;
    private final AuditRecorder recorder;
    private final Clock clock;

    public AuditingRouteRequestPort(RouteRequestPort router, AuditRecorder recorder, Clock clock) {
        this.router = Objects.requireNonNull(router, "router");
        this.recorder = Objects.requireNonNull(recorder, "recorder");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public void route(RouterRequest request, RouterResponse response) throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(response, "response");
        if (!recorder.records(request)) {
            router.route(request, response);
            return;
        }
        RecordingRouterResponse recording = new RecordingRouterResponse(response);
        Instant start = clock.instant();
        RequestOutcome outcome = RequestOutcome.FAILED;
        try {
            router.route(request, recording);
            outcome = RequestOutcome.COMPLETED;
        } catch (IOException e) {
            outcome = RequestOutcome.ABORTED;
            throw e;
        } finally {
            recorder.record(new AuditedExchange(request, recording.routedTo(), recording.status(), recording.headers(),
                    recording.body(), outcome, start, Duration.between(start, clock.instant())));
        }
    }
}
