package com.linkintersystems.myai.domain.image;

import java.util.Objects;

public record ImageRepository(String registry, String path) {

    public static final String DOCKER_HUB = "docker.io";

    public ImageRepository {
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(path, "path");
        if (registry.isBlank() || path.isBlank()) {
            throw new IllegalArgumentException("An image repository needs a registry and a path: " + registry + "/" + path);
        }
    }

    public boolean isOnDockerHub() {
        return registry.equals(DOCKER_HUB);
    }

    @Override
    public String toString() {
        return registry + "/" + path;
    }
}
