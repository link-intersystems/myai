package com.linkintersystems.myai.domain.audit;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class RecordedHeaders {

    private static final Set<String> CREDENTIALS = Set.of("authorization", "proxy-authorization", "x-api-key", "cookie",
            "set-cookie");

    private final Map<String, String> headers;

    public RecordedHeaders(Map<String, String> headers) {
        this.headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
    }

    public Map<String, String> withoutCredentials() {
        return headers.entrySet().stream()
                .filter(header -> !CREDENTIALS.contains(header.getKey().toLowerCase(Locale.ROOT)))
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
