package com.linkintersystems.myai.plugins.ollama;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

final class ModelParameters {

    private static final Pattern INTEGER = Pattern.compile("-?\\d{1,18}");
    private static final Pattern DECIMAL = Pattern.compile("-?\\d*\\.\\d+([eE]-?\\d+)?");
    private static final String STOP = "stop";

    private final String text;

    ModelParameters(String text) {
        this.text = Objects.requireNonNull(text, "text");
    }

    Map<String, Object> values() {
        Map<String, Object> values = new LinkedHashMap<>();
        List<Object> stops = new ArrayList<>();
        text.lines().map(String::strip).filter(line -> !line.isEmpty()).forEach(line -> {
            String[] parts = line.split("\\s+", 2);
            Object value = typed(parts.length > 1 ? parts[1].strip() : "");
            if (parts[0].equals(STOP)) {
                stops.add(value);
            } else {
                values.put(parts[0], value);
            }
        });
        if (!stops.isEmpty()) {
            values.put(STOP, stops);
        }
        return values;
    }

    private Object typed(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        if (INTEGER.matcher(value).matches()) {
            return Long.parseLong(value);
        }
        if (DECIMAL.matcher(value).matches()) {
            return Double.parseDouble(value);
        }
        if (value.equals("true") || value.equals("false")) {
            return Boolean.parseBoolean(value);
        }
        return value;
    }
}
