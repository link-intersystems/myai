package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.registry.RegistryHost;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;

final class StubAddresses implements RegistryAddresses {

    private final URI stub;

    StubAddresses(URI stub) {
        this.stub = Objects.requireNonNull(stub, "stub");
    }

    @Override
    public URI registryApi(RegistryHost registry) {
        return stub;
    }

    @Override
    public Optional<URI> dockerHubApi(RegistryHost registry) {
        return registry.isDockerHub() ? Optional.of(stub) : Optional.empty();
    }
}
