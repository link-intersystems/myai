package com.linkintersystems.myai.application.throughput;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.throughput.ThroughputHistory;
import com.linkintersystems.myai.domain.throughput.TokenRate;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.router.RoutedTo;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import com.linkintersystems.myai.port.in.router.RouterResponse;
import com.linkintersystems.myai.port.out.throughput.ThroughputSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.throughput.TokenUsagePort;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class MeteringRouteRequestPort implements RouteRequestPort {

    private final RouteRequestPort router;
    private final RoutedServices services;
    private final ThroughputSettingsRepositoryPort settings;
    private final TokenUsagePort usage;
    private final ThroughputHistory history;
    private final Clock clock;

    public MeteringRouteRequestPort(RouteRequestPort router, RoutedServices services, ThroughputSettingsRepositoryPort settings,
            TokenUsagePort usage, ThroughputHistory history, Clock clock) {
        this.router = Objects.requireNonNull(router, "router");
        this.services = Objects.requireNonNull(services, "services");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.usage = Objects.requireNonNull(usage, "usage");
        this.history = Objects.requireNonNull(history, "history");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public void route(RouterRequest request, RouterResponse response) throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(response, "response");
        if (!settings.enabled()) {
            router.route(request, response);
            return;
        }
        MeteringRouterResponse metering = new MeteringRouterResponse(response, clock);
        Instant start = clock.instant();
        router.route(request, metering);
        metering.successfullyRoutedTo().ifPresent(routed -> record(routed, metering, start, clock.instant()));
    }

    private void record(RoutedTo routed, MeteringRouterResponse metering, Instant start, Instant end) {
        Duration generationTime = Duration.between(metering.generationStart(start), metering.generationEnd(end));
        Optional<LlmServiceId> service = services.idOf(routed.service());
        Optional<TokenRate> rate = usage.generatedTokens(metering.body()).flatMap(tokens -> tokens.rate(generationTime));
        if (service.isPresent() && rate.isPresent()) {
            history.record(service.get().value(), routed.model().orElse(""), rate.get());
        }
    }
}
