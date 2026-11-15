package com.linkintersystems.myai.adapter.registry;

import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

record StubRequest(String method, URI target, Map<String, String> headers) {

    StubRequest {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(target, "target");
        headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
    }

    String path() {
        return target.getPath();
    }

    String query() {
        return Objects.requireNonNullElse(target.getRawQuery(), "");
    }

    Optional<String> header(String name) {
        return Optional.ofNullable(headers.get(name.toLowerCase()));
    }

    @Override
    public String toString() {
        return method + " " + target;
    }
}
