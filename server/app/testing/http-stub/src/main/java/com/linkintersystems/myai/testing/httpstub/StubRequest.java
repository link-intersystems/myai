package com.linkintersystems.myai.testing.httpstub;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record StubRequest(String method, URI target, Map<String, String> headers, byte[] body) {

    public StubRequest {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(target, "target");
        headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
        body = Objects.requireNonNull(body, "body").clone();
    }

    @Override
    public byte[] body() {
        return body.clone();
    }

    public String bodyText() {
        return new String(body, StandardCharsets.UTF_8);
    }

    public String path() {
        return target.getPath();
    }

    public String query() {
        return Objects.requireNonNullElse(target.getRawQuery(), "");
    }

    public Optional<String> header(String name) {
        return Optional.ofNullable(headers.get(name.toLowerCase()));
    }

    @Override
    public String toString() {
        return method + " " + target;
    }
}
