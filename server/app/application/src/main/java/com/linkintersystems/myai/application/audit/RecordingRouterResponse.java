package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.port.in.router.RoutedTo;
import com.linkintersystems.myai.port.in.router.RouterResponse;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class RecordingRouterResponse implements RouterResponse {

    private final RouterResponse delegate;
    private final ByteArrayOutputStream body = new ByteArrayOutputStream();
    private int status;
    private Map<String, String> headers = Map.of();
    private Optional<RoutedTo> routed = Optional.empty();

    RecordingRouterResponse(RouterResponse delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public OutputStream start(int status, Map<String, String> headers) throws IOException {
        this.status = status;
        this.headers = Map.copyOf(headers);
        return new CopyingOutputStream(delegate.start(status, headers));
    }

    @Override
    public void routed(RoutedTo routed) {
        this.routed = Optional.of(routed);
        delegate.routed(routed);
    }

    int status() {
        return status;
    }

    Map<String, String> headers() {
        return headers;
    }

    byte[] body() {
        return body.toByteArray();
    }

    Optional<RoutedTo> routedTo() {
        return routed;
    }

    private final class CopyingOutputStream extends FilterOutputStream {

        private CopyingOutputStream(OutputStream client) {
            super(client);
        }

        @Override
        public void write(int b) throws IOException {
            body.write(b);
            out.write(b);
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            body.write(bytes, offset, length);
            out.write(bytes, offset, length);
        }
    }
}
