package com.linkintersystems.myai.plugins.agentsupport;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

final class Usage {

    static final String MODEL = "model";
    static final String INPUT_TOKENS = "input tokens";
    static final String OUTPUT_TOKENS = "output tokens";

    private final Map<String, String> values = new LinkedHashMap<>();

    Usage model(JsonNode model) {
        return put(MODEL, Objects.requireNonNull(model, "model"));
    }

    Usage inputTokens(JsonNode tokens) {
        return put(INPUT_TOKENS, Objects.requireNonNull(tokens, "tokens"));
    }

    Usage outputTokens(JsonNode tokens) {
        return put(OUTPUT_TOKENS, Objects.requireNonNull(tokens, "tokens"));
    }

    Map<String, String> values() {
        return Map.copyOf(values);
    }

    private Usage put(String key, JsonNode value) {
        if (value.isValueNode() && !value.isNull() && !value.asText().isEmpty()) {
            values.put(key, value.asText());
        }
        return this;
    }
}
