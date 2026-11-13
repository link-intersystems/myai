package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

final class HttpServiceConnection implements ServiceConnection {

    private final URI address;
    private final ServiceHttpPort http;

    HttpServiceConnection(URI address, ServiceHttpPort http) {
        this.address = Objects.requireNonNull(address, "address");
        this.http = Objects.requireNonNull(http, "http");
    }

    @Override
    public HttpResult get(String path) {
        return http.send("GET", uri(path), Optional.empty());
    }

    @Override
    public HttpResult post(String path, String json) {
        return http.send("POST", uri(path), Optional.of(json));
    }

    @Override
    public HttpResult delete(String path, String json) {
        return http.send("DELETE", uri(path), Optional.of(json));
    }

    @Override
    public HttpResult postStreaming(String path, String json, Predicate<String> lines) {
        return http.stream(uri(path), json, lines);
    }

    private URI uri(String path) {
        Objects.requireNonNull(path, "path");
        if (!path.startsWith("/") || path.startsWith("//")) {
            throw new IllegalArgumentException("A service path must start with a single /: " + path);
        }
        return address.resolve(path);
    }
}
