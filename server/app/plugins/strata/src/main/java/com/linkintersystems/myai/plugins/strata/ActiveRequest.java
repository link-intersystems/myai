package com.linkintersystems.myai.plugins.strata;

import java.util.Objects;
import java.util.Optional;

public record ActiveRequest(String id, String state, long promptTokens, Optional<ContextFill> contextFill) {

    private static final int SHORT_ID_LENGTH = 8;

    public ActiveRequest {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(contextFill, "contextFill");
    }

    public String text() {
        return "Request " + shortId() + " " + state + " · " + contextFill.map(ContextFill::text).orElse("prompt " + promptTokens + " tokens");
    }

    private String shortId() {
        return id.length() > SHORT_ID_LENGTH ? id.substring(0, SHORT_ID_LENGTH) : id;
    }
}
