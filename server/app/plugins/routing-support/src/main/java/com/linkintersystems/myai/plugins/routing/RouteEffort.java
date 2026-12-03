package com.linkintersystems.myai.plugins.routing;

import com.linkintersystems.myai.plugin.api.Effort;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class RouteEffort {

    public static final String FIELD = "effort";

    public Optional<Effort> of(Map<String, String> route) {
        Objects.requireNonNull(route, "route");
        return parsed(route.getOrDefault(FIELD, ""));
    }

    public boolean isValid(String value) {
        Objects.requireNonNull(value, "value");
        return value.isEmpty() || choices().stream().anyMatch(effort -> effort.name().equals(value));
    }

    public List<Effort> choices() {
        return Arrays.asList(Effort.values());
    }

    public Optional<Effort> parsed(String value) {
        Objects.requireNonNull(value, "value");
        return value.isEmpty() ? Optional.empty() : Optional.of(Effort.valueOf(value));
    }
}
