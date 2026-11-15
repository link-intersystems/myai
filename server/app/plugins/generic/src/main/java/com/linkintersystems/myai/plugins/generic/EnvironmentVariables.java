package com.linkintersystems.myai.plugins.generic;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

final class EnvironmentVariables {

    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private final String text;

    EnvironmentVariables(String text) {
        this.text = Objects.requireNonNull(text, "text");
    }

    Map<String, String> parse(List<String> errors) {
        Map<String, String> variables = new LinkedHashMap<>();
        for (String line : new TextLines(text).lines()) {
            int separator = line.indexOf('=');
            String name = separator < 0 ? line : line.substring(0, separator).strip();
            if (separator < 0 || !isName(name)) {
                errors.add("Environment: \"" + line + "\" is no NAME=value");
            } else {
                variables.put(name, line.substring(separator + 1));
            }
        }
        return variables;
    }

    boolean isName(String name) {
        return NAME.matcher(name).matches();
    }
}
