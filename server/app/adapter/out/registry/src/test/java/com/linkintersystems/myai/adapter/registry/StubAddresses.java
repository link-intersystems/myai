package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.image.ImageRepository;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;

final class StubAddresses implements RegistryAddresses {

    private final URI stub;

    StubAddresses(URI stub) {
        this.stub = Objects.requireNonNull(stub, "stub");
    }

    @Override
    public URI registryApi(ImageRepository repository) {
        return stub;
    }

    @Override
    public Optional<URI> dockerHubApi(ImageRepository repository) {
        return repository.isOnDockerHub() ? Optional.of(stub) : Optional.empty();
    }
}
