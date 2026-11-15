package com.linkintersystems.myai.port.out.router;

import java.net.URI;
import java.util.Map;
import java.util.Objects;

public record ForwardedRequest(String method, URI uri, Map<String, String> headers, byte[] body) {

    public ForwardedRequest {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(uri, "uri");
        headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
        Objects.requireNonNull(body, "body");
    }
}
