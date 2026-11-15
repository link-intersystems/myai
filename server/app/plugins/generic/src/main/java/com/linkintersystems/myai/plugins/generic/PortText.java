package com.linkintersystems.myai.plugins.generic;

import java.util.Objects;
import java.util.Optional;

record PortText(String text) {

    private static final int HIGHEST = 65535;

    PortText {
        Objects.requireNonNull(text, "text");
    }

    Optional<Integer> port() {
        try {
            int port = Integer.parseInt(text.strip());
            return port >= 1 && port <= HIGHEST ? Optional.of(port) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
