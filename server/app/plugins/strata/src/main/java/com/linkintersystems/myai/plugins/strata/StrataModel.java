package com.linkintersystems.myai.plugins.strata;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

record StrataModel(String key) {

    static final Pattern FORMAT = Pattern.compile("([a-z0-9][a-z0-9._-]*/)?[A-Za-z0-9][A-Za-z0-9._-]*");
    private static final String FAMILY_SEPARATOR = "/";

    StrataModel {
        Objects.requireNonNull(key, "key");
    }

    Optional<String> family() {
        int separator = key.indexOf(FAMILY_SEPARATOR);
        return separator < 0 ? Optional.empty() : Optional.of(key.substring(0, separator));
    }

    String size() {
        return key.substring(key.indexOf(FAMILY_SEPARATOR) + 1);
    }
}
