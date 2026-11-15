package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.registry.RegistryHost;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;

public final class PublicRegistryAddresses implements RegistryAddresses {

    private static final URI DOCKER_HUB_REGISTRY = URI.create("https://registry-1.docker.io");
    private static final URI DOCKER_HUB_API = URI.create("https://hub.docker.com");

    @Override
    public URI registryApi(RegistryHost registry) {
        Objects.requireNonNull(registry, "registry");
        return registry.isDockerHub() ? DOCKER_HUB_REGISTRY : URI.create("https://" + registry.value());
    }

    @Override
    public Optional<URI> dockerHubApi(RegistryHost registry) {
        Objects.requireNonNull(registry, "registry");
        return registry.isDockerHub() ? Optional.of(DOCKER_HUB_API) : Optional.empty();
    }
}
