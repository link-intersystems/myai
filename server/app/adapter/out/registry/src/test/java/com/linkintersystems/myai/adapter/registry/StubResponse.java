package com.linkintersystems.myai.adapter.registry;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

record StubResponse(int status, Map<String, String> headers, String body) {

    StubResponse {
        headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
        Objects.requireNonNull(body, "body");
    }

    StubResponse(int status, String jsonBody) {
        this(status, Map.of("Content-Type", "application/json"), jsonBody);
    }

    StubResponse withHeader(String name, String value) {
        Map<String, String> changed = new LinkedHashMap<>(headers);
        changed.put(name, value);
        return new StubResponse(status, changed, body);
    }
}
