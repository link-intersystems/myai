package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.image.ImageRepository;
import java.net.URI;
import java.util.Optional;

public interface RegistryAddresses {

    URI registryApi(ImageRepository repository);

    Optional<URI> dockerHubApi(ImageRepository repository);
}
