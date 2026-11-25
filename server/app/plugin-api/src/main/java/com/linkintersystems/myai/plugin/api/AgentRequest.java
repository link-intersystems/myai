package com.linkintersystems.myai.plugin.api;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public record AgentRequest(String path, Map<String, String> headers, byte[] body) {

    public AgentRequest {
        Objects.requireNonNull(path, "path");
        headers = Objects.requireNonNull(headers, "headers").entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(entry -> entry.getKey().toLowerCase(Locale.ROOT), Map.Entry::getValue,
                        (first, second) -> first));
        body = Objects.requireNonNull(body, "body").clone();
    }

    public Optional<String> header(String name) {
        Objects.requireNonNull(name, "name");
        return Optional.ofNullable(headers.get(name.toLowerCase(Locale.ROOT))).filter(value -> !value.isBlank());
    }

    @Override
    public byte[] body() {
        return body.clone();
    }
}
