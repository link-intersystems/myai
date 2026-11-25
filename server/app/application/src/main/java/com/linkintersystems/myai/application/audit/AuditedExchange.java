package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.RequestOutcome;
import com.linkintersystems.myai.port.in.router.RoutedTo;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

record AuditedExchange(RouterRequest request, Optional<RoutedTo> routed, int status, Map<String, String> responseHeaders,
        byte[] responseBody, RequestOutcome outcome, Instant at, Duration duration) {

    AuditedExchange {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(routed, "routed");
        responseHeaders = Map.copyOf(Objects.requireNonNull(responseHeaders, "responseHeaders"));
        Objects.requireNonNull(responseBody, "responseBody");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(duration, "duration");
    }
}
