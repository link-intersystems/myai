package com.linkintersystems.myai.domain.profile;

import java.util.Objects;

public record LlmProfileWarning(String message) {

    public LlmProfileWarning {
        Objects.requireNonNull(message, "message");
    }

    @Override
    public String toString() {
        return message;
    }
}
