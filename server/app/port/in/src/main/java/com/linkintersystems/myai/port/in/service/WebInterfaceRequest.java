package com.linkintersystems.myai.port.in.service;

import java.util.Map;
import java.util.Objects;

public record WebInterfaceRequest(String serviceId, String name, String method, String path, Map<String, String> headers, byte[] body) {

    public WebInterfaceRequest {
        Objects.requireNonNull(serviceId, "serviceId");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(path, "path");
        headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
        Objects.requireNonNull(body, "body");
    }
}
