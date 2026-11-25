package com.linkintersystems.myai.port.in.router;

import java.util.Map;
import java.util.Objects;

public record RouterRequest(String method, String path, Map<String, String> headers, byte[] body, RouterCaller caller) {

    public RouterRequest {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(path, "path");
        headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(caller, "caller");
    }
}
