package com.linkintersystems.myai.application.service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class WebInterfaceHeaders {

    private static final Set<String> NOT_FROM_CLIENT = Set.of("host", "connection", "content-length", "expect", "upgrade",
            "keep-alive", "transfer-encoding", "te", "trailer", "proxy-authorization", "proxy-connection", "authorization",
            "x-api-key", "x-forwarded-for", "x-forwarded-host", "x-forwarded-proto", "x-forwarded-prefix", "x-real-ip",
            "forwarded", "http2-settings");

    Map<String, String> of(Map<String, String> client, Map<String, String> credentials) {
        Map<String, String> headers = new LinkedHashMap<>();
        client.forEach((name, value) -> {
            if (!NOT_FROM_CLIENT.contains(name.toLowerCase(Locale.ROOT))) {
                headers.put(name, value);
            }
        });
        headers.putAll(credentials);
        return headers;
    }
}
