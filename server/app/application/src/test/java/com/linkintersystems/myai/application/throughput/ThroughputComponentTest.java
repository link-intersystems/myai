package com.linkintersystems.myai.application.throughput;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.throughput.GeneratedTokens;
import com.linkintersystems.myai.domain.throughput.ModelThroughput;
import com.linkintersystems.myai.domain.throughput.ThroughputHistory;
import com.linkintersystems.myai.domain.throughput.TokenRate;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.router.RoutedTo;
import com.linkintersystems.myai.port.in.router.RouterCaller;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import com.linkintersystems.myai.port.in.router.RouterResponse;
import com.linkintersystems.myai.port.out.throughput.ThroughputSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.throughput.TokenUsagePortMock;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ThroughputComponentTest {

    private static final LlmServiceId OLLAMA = new LlmServiceId("ollama");
    private static final Map<String, String> SSE = Map.of("content-type", "text/event-stream");
    private static final Map<String, String> JSON = Map.of("Content-Type", "application/json");

    private final MutableClock clock = new MutableClock();
    private final ThroughputSettingsRepositoryPortMock settings = new ThroughputSettingsRepositoryPortMock();
    private final TokenUsagePortMock usage = new TokenUsagePortMock();
    private final ThroughputHistory history = new ThroughputHistory(10);
    private final ViewThroughputPortImplementor view = new ViewThroughputPortImplementor(settings, history);
    private final ThroughputMeteringPortImplementor metering = new ThroughputMeteringPortImplementor(settings, history);

    @Test
    void measuresAStreamFromItsFirstToItsLastChunk() throws IOException {
        usage.answer(new GeneratedTokens(60, Optional.empty()));

        route(200, SSE, "data: a\n\n", "data: b\n\n");

        assertThat(view.throughputOf(OLLAMA)).containsExactly(new ModelThroughput("qwen3:8b", new TokenRate(20), new TokenRate(20), 1));
        assertThat(new String(usage.lastBody(), StandardCharsets.UTF_8)).isEqualTo("data: a\n\ndata: b\n\n");
    }

    @Test
    void measuresAPlainResponseFromTheRequestOnAndPrefersAReportedGenerationTime() throws IOException {
        usage.answer(new GeneratedTokens(60, Optional.empty()));
        route(200, JSON, "{}");
        usage.answer(new GeneratedTokens(60, Optional.of(Duration.ofSeconds(3))));
        route(200, JSON, "{}");

        assertThat(view.throughputOf(OLLAMA)).containsExactly(new ModelThroughput("qwen3:8b", new TokenRate(20), new TokenRate(40), 2));
    }

    @Test
    void ignoresFailedResponses() throws IOException {
        usage.answer(new GeneratedTokens(60, Optional.empty()));

        route(500, JSON, "{}");

        assertThat(view.throughputOf(OLLAMA)).isEmpty();
    }

    @Test
    void measuresAndShowsNothingWhileSwitchedOffAndForgetsWhatItMeasured() throws IOException {
        usage.answer(new GeneratedTokens(60, Optional.empty()));
        route(200, JSON, "{}");

        metering.enable(false);
        route(200, JSON, "{}");
        metering.enable(true);

        assertThat(metering.enabled()).isTrue();
        assertThat(view.throughputOf(OLLAMA)).isEmpty();
    }

    private void route(int status, Map<String, String> headers, String... chunks) throws IOException {
        RouteRequestPort service = (request, response) -> {
            response.routed(new RoutedTo("strategy", "ollama-rocm", Optional.of("qwen3:8b")));
            clock.advance(Duration.ofSeconds(1));
            try (OutputStream out = response.start(status, headers)) {
                for (String chunk : chunks) {
                    out.write(chunk.getBytes(StandardCharsets.UTF_8));
                    clock.advance(Duration.ofSeconds(3));
                }
            }
        };
        RoutedServices services = segment -> segment.equals("ollama-rocm") ? Optional.of(OLLAMA) : Optional.empty();
        new MeteringRouteRequestPort(service, services, settings, usage, history, clock)
                .route(new RouterRequest("POST", "/v1/messages", Map.of(), new byte[0], RouterCaller.ANONYMOUS), discarding());
    }

    private RouterResponse discarding() {
        return (status, headers) -> new ByteArrayOutputStream();
    }

    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2026-12-04T12:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
