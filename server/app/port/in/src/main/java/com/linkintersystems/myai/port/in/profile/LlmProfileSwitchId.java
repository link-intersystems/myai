package com.linkintersystems.myai.port.in.profile;

import java.util.Objects;

public record LlmProfileSwitchId(String value) {

    public LlmProfileSwitchId {
        Objects.requireNonNull(value, "value");
        if (value.isBlank()) {
            throw new IllegalArgumentException("An LLM profile switch id must not be blank");
        }
    }
}
