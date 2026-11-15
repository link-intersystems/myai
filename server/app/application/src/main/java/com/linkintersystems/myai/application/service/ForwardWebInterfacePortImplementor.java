package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.port.in.service.ForwardWebInterfacePort;
import com.linkintersystems.myai.port.in.service.WebInterfaceRequest;
import com.linkintersystems.myai.port.in.service.WebInterfaceResponse;
import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.linkintersystems.myai.port.out.router.ForwardingPort;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class ForwardWebInterfacePortImplementor implements ForwardWebInterfacePort {

    private final ServiceEndpoints endpoints;
    private final ForwardingPort forwarding;

    public ForwardWebInterfacePortImplementor(ServiceEndpoints endpoints, ForwardingPort forwarding) {
        this.endpoints = Objects.requireNonNull(endpoints, "endpoints");
        this.forwarding = Objects.requireNonNull(forwarding, "forwarding");
    }

    @Override
    public void forward(WebInterfaceRequest request, WebInterfaceResponse response) throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(response, "response");
        switch (endpoints.webInterfaceOf(request.serviceId(), request.name())) {
            case ServiceEndpoint.Reachable web -> forwarding.forward(new ForwardedRequest(request.method(),
                    URI.create(withoutTrailingSlash(web.address().toString()) + request.path()),
                    new WebInterfaceHeaders().of(request.headers(), web.headers()), request.body()),
                    (status, headers) -> response.start(status, framable(headers)));
            case ServiceEndpoint.Unreachable unreachable -> unavailable(response, unreachable.reason());
        }
    }

    private Map<String, String> framable(Map<String, String> headers) {
        Map<String, String> framable = new LinkedHashMap<>();
        headers.forEach((name, value) -> framable.put(name, name.equalsIgnoreCase("X-Frame-Options") ? "SAMEORIGIN" : value));
        return framable;
    }

    private void unavailable(WebInterfaceResponse response, String reason) throws IOException {
        try (OutputStream out = response.start(503, Map.of("Content-Type", "text/plain; charset=utf-8"))) {
            out.write(reason.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String withoutTrailingSlash(String address) {
        return address.endsWith("/") ? address.substring(0, address.length() - 1) : address;
    }
}
