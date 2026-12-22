package com.linkintersystems.myai.port.in.modelmanager;

import java.util.Objects;

public record InstalledModelView(String name, long sizeBytes, boolean complete, boolean selected, boolean loaded) {

    public InstalledModelView {
        Objects.requireNonNull(name, "name");
    }
}
