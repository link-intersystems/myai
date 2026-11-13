package com.linkintersystems.myai.application.service;

import java.net.URI;
import java.util.Map;
import java.util.Objects;

public sealed interface ServiceEndpoint {

    record Reachable(String name, URI address, Map<String, String> headers) implements ServiceEndpoint {

        public Reachable {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(address, "address");
            headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
        }
    }

    record Unreachable(String reason) implements ServiceEndpoint {

        public Unreachable {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
