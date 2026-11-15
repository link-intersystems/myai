package com.linkintersystems.myai.plugins.ollama;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Objects;
import java.util.regex.Pattern;

record KeepAlive(String value) {

    private static final Pattern SECONDS = Pattern.compile("-?\\d+");

    KeepAlive {
        Objects.requireNonNull(value, "value");
    }

    void writeTo(ObjectNode request) {
        if (SECONDS.matcher(value).matches()) {
            request.put("keep_alive", Integer.parseInt(value));
        } else {
            request.put("keep_alive", value);
        }
    }
}
