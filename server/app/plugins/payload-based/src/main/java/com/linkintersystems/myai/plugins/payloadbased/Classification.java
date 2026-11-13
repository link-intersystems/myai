package com.linkintersystems.myai.plugins.payloadbased;

import java.util.Map;
import java.util.Objects;

public record Classification(String route, Map<String, Double> probabilities, double confidence) {

    public Classification {
        Objects.requireNonNull(route, "route");
        probabilities = Map.copyOf(Objects.requireNonNull(probabilities, "probabilities"));
    }
}
