package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.port.in.router.RouterResponse;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

final class CapturedResponse implements RouterResponse {

    private final ByteArrayOutputStream body = new ByteArrayOutputStream();
    private int status;
    private Map<String, String> headers = Map.of();

    @Override
    public OutputStream start(int status, Map<String, String> headers) {
        this.status = status;
        this.headers = Map.copyOf(headers);
        return body;
    }

    int status() {
        return status;
    }

    Map<String, String> headers() {
        return headers;
    }

    String body() {
        return body.toString(StandardCharsets.UTF_8);
    }
}
