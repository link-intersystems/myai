package com.linkintersystems.myai.application.router;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class ForwardedHeaders {

    private static final Set<String> FROM_CLIENT = Set.of("content-type", "accept", "anthropic-version", "anthropic-beta",
            "openai-organization", "openai-project", "user-agent");

    Map<String, String> of(Map<String, String> client, Map<String, String> credentials) {
        Map<String, String> headers = new LinkedHashMap<>();
        client.forEach((name, value) -> {
            if (FROM_CLIENT.contains(name.toLowerCase(Locale.ROOT))) {
                headers.put(name, value);
            }
        });
        headers.putAll(credentials);
        return headers;
    }
}
