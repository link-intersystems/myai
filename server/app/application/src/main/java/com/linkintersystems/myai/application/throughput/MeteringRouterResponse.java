package com.linkintersystems.myai.application.throughput;

import com.linkintersystems.myai.port.in.router.RoutedTo;
import com.linkintersystems.myai.port.in.router.RouterResponse;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class MeteringRouterResponse implements RouterResponse {

    private static final int MAX_BODY_BYTES = 8 * 1024 * 1024;
    private static final int OK = 200;

    private final RouterResponse delegate;
    private final Clock clock;
    private final ByteArrayOutputStream body = new ByteArrayOutputStream();
    private int status;
    private boolean streamed;
    private boolean truncated;
    private Optional<RoutedTo> routed = Optional.empty();
    private Optional<Instant> firstWrite = Optional.empty();
    private Optional<Instant> lastWrite = Optional.empty();

    MeteringRouterResponse(RouterResponse delegate, Clock clock) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public OutputStream start(int status, Map<String, String> headers) throws IOException {
        this.status = status;
        this.streamed = isStream(headers);
        return new MeteringOutputStream(delegate.start(status, headers));
    }

    @Override
    public void routed(RoutedTo routed) {
        this.routed = Optional.of(routed);
        delegate.routed(routed);
    }

    Optional<RoutedTo> successfullyRoutedTo() {
        return routed.filter(to -> status == OK && !truncated && firstWrite.isPresent());
    }

    byte[] body() {
        return body.toByteArray();
    }

    Instant generationStart(Instant requestStart) {
        return streamed ? firstWrite.orElse(requestStart) : requestStart;
    }

    Instant generationEnd(Instant requestEnd) {
        return lastWrite.orElse(requestEnd);
    }

    private boolean isStream(Map<String, String> headers) {
        return headers.entrySet().stream().filter(header -> header.getKey().equalsIgnoreCase("Content-Type"))
                .map(header -> header.getValue().toLowerCase(Locale.ROOT))
                .anyMatch(type -> type.contains("event-stream") || type.contains("ndjson"));
    }

    private void observe(byte[] bytes, int offset, int length) {
        Instant now = clock.instant();
        firstWrite = firstWrite.or(() -> Optional.of(now));
        lastWrite = Optional.of(now);
        if (truncated || body.size() + length > MAX_BODY_BYTES) {
            truncated = true;
            body.reset();
            return;
        }
        body.write(bytes, offset, length);
    }

    private final class MeteringOutputStream extends FilterOutputStream {

        private MeteringOutputStream(OutputStream client) {
            super(client);
        }

        @Override
        public void write(int b) throws IOException {
            out.write(b);
            observe(new byte[] {(byte) b}, 0, 1);
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            out.write(bytes, offset, length);
            observe(bytes, offset, length);
        }
    }
}
