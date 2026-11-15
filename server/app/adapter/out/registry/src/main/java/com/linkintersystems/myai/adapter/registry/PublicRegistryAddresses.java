package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.image.ImageRepository;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;

public final class PublicRegistryAddresses implements RegistryAddresses {

    private static final URI DOCKER_HUB_REGISTRY = URI.create("https://registry-1.docker.io");
    private static final URI DOCKER_HUB_API = URI.create("https://hub.docker.com");

    @Override
    public URI registryApi(ImageRepository repository) {
        Objects.requireNonNull(repository, "repository");
        return repository.isOnDockerHub() ? DOCKER_HUB_REGISTRY : URI.create("https://" + repository.registry());
    }

    @Override
    public Optional<URI> dockerHubApi(ImageRepository repository) {
        Objects.requireNonNull(repository, "repository");
        return repository.isOnDockerHub() ? Optional.of(DOCKER_HUB_API) : Optional.empty();
    }
}
