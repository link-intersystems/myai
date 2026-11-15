package com.linkintersystems.myai.domain.registry;

import com.linkintersystems.myai.domain.image.ImageRepository;
import java.util.Objects;

public record RegistryHost(String value) implements Comparable<RegistryHost> {

    public static final String DOCKER_HUB = ImageRepository.DOCKER_HUB;

    public RegistryHost {
        value = new RegistryHostName(Objects.requireNonNull(value, "value")).normalized();
    }

    public RegistryHost(ImageRepository repository) {
        this(Objects.requireNonNull(repository, "repository").registry());
    }

    public boolean isDockerHub() {
        return value.equals(DOCKER_HUB);
    }

    @Override
    public int compareTo(RegistryHost other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
