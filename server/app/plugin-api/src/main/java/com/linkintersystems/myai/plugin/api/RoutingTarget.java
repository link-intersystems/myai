package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public record RoutingTarget(String id, String name, String type, boolean reachable) {

    public RoutingTarget {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
    }
}
