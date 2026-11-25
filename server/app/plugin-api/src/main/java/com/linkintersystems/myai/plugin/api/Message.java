package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Objects;

public record Message(String role, List<Part> parts) {

    public Message {
        Objects.requireNonNull(role, "role");
        parts = List.copyOf(Objects.requireNonNull(parts, "parts"));
    }
}
