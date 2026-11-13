package com.linkintersystems.myai.plugins.routing;

import java.util.Map;
import java.util.Objects;

public record RouteRow(int index, Map<String, String> values, boolean brokenService) {

    public RouteRow {
        values = Map.copyOf(Objects.requireNonNull(values, "values"));
    }

    public String get(String field) {
        return values.getOrDefault(field, "");
    }
}
