package com.linkintersystems.myai.port.in.audit;

import java.util.List;
import java.util.Objects;

public record MessageView(String role, List<PartView> parts) {

    public MessageView {
        Objects.requireNonNull(role, "role");
        parts = List.copyOf(Objects.requireNonNull(parts, "parts"));
    }
}
