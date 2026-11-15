package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import java.net.URI;
import java.util.Optional;

public interface RegistryAddresses {

    URI registryApi(RegistryHost registry);

    Optional<URI> dockerHubApi(RegistryHost registry);

    default URI registryApi(ImageRepository repository) {
        return registryApi(new RegistryHost(repository));
    }

    default Optional<URI> dockerHubApi(ImageRepository repository) {
        return dockerHubApi(new RegistryHost(repository));
    }
}
