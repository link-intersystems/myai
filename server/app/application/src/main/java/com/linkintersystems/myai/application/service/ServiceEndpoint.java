package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public sealed interface ServiceEndpoint {

    record Reachable(String name, URI address, Map<String, String> headers, Set<ApiFlavor> apis) implements ServiceEndpoint {

        public Reachable {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(address, "address");
            headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
            apis = Set.copyOf(Objects.requireNonNull(apis, "apis"));
        }
    }

    record Unreachable(String reason) implements ServiceEndpoint {

        public Unreachable {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
