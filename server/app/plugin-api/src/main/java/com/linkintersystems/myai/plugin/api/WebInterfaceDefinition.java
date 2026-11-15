package com.linkintersystems.myai.plugin.api;

import java.util.Objects;
import java.util.Optional;

public record WebInterfaceDefinition(String name, String title, String path, Optional<Integer> port, boolean exportedByDefault) {

    public WebInterfaceDefinition {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(port, "port");
    }

    public WebInterfaceDefinition(String name, String title, String path, boolean exportedByDefault) {
        this(name, title, path, Optional.empty(), exportedByDefault);
    }
}
