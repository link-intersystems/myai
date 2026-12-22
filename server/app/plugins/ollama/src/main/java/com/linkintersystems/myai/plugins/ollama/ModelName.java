package com.linkintersystems.myai.plugins.ollama;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

record ModelName(String name) {

    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:/-]{0,199}");

    ModelName {
        Objects.requireNonNull(name, "name");
    }

    boolean isValid() {
        return FORMAT.matcher(name).matches() && !name.contains("..") && !name.contains("//");
    }

    Optional<String> problem() {
        if (name.isBlank()) {
            return Optional.of("Enter a model name, e.g. qwen3-coder:30b");
        }
        return isValid() ? Optional.empty()
                : Optional.of("A model name starts with a letter or digit and has only letters, digits and . _ : / - (at most 200, no .. or //)");
    }
}
