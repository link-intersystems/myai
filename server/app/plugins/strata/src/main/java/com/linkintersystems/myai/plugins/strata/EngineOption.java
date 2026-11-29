package com.linkintersystems.myai.plugins.strata;

import java.util.Objects;
import java.util.regex.Pattern;

record EngineOption(String key, Pattern format, String error) {

    EngineOption {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(error, "error");
    }

    boolean accepts(String text) {
        return text.isEmpty() || format.matcher(text).matches();
    }

    String enabledKey() {
        return key + "-enabled";
    }

    String assignment(String value) {
        return key + "=" + value;
    }
}
