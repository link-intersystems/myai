package com.linkintersystems.myai.plugins.ollama;

import java.util.Objects;

record PullMarker(String fileName) {

    private static final String ENCODED_SLASH = "%2F";

    PullMarker {
        Objects.requireNonNull(fileName, "fileName");
    }

    String model() {
        return fileName.strip().replace(ENCODED_SLASH, "/");
    }
}
