package com.linkintersystems.myai.plugins.ollama;

import java.util.Map;
import java.util.Objects;

record ModelSource(String ggufPath, Map<String, String> fields, Map<String, Object> parameters) {

    ModelSource {
        Objects.requireNonNull(ggufPath, "ggufPath");
        fields = Map.copyOf(Objects.requireNonNull(fields, "fields"));
        parameters = Map.copyOf(Objects.requireNonNull(parameters, "parameters"));
    }
}
