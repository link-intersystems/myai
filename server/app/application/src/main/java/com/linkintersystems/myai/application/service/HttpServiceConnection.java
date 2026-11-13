package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

final class HttpServiceConnection implements ServiceConnection {

    private final URI address;
    private final Map<String, String> headers;
    private final ServiceHttpPort http;

    HttpServiceConnection(URI address, Map<String, String> headers, ServiceHttpPort http) {
        this.address = Objects.requireNonNull(address, "address");
        this.headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
        this.http = Objects.requireNonNull(http, "http");
    }

    @Override
    public HttpResult get(String path) {
        return http.send("GET", uri(path), headers, Optional.empty());
    }

    @Override
    public HttpResult post(String path, String json) {
        return http.send("POST", uri(path), headers, Optional.of(json));
    }

    @Override
    public HttpResult delete(String path, String json) {
        return http.send("DELETE", uri(path), headers, Optional.of(json));
    }

    @Override
    public HttpResult postStreaming(String path, String json, Predicate<String> lines) {
        return http.stream(uri(path), headers, json, lines);
    }

    private URI uri(String path) {
        Objects.requireNonNull(path, "path");
        if (!path.startsWith("/") || path.startsWith("//")) {
            throw new IllegalArgumentException("A service path must start with a single /: " + path);
        }
        String base = address.toString();
        return URI.create((base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + path);
    }
}
