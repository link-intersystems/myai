package com.linkintersystems.myai.port.in.router;

import java.util.Objects;
import java.util.Optional;

public record RoutedTo(String strategy, String service, Optional<String> model) {

    public RoutedTo {
        Objects.requireNonNull(strategy, "strategy");
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(model, "model");
    }
}
